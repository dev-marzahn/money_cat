package dev.marzahn.money_cat.data.repo

import dev.marzahn.money_cat.data.db.AmountChangeEntity
import dev.marzahn.money_cat.data.db.ContractEntity
import dev.marzahn.money_cat.data.db.ContractOrigin
import dev.marzahn.money_cat.data.db.ContractPartEntity
import dev.marzahn.money_cat.data.db.DismissedSuggestionEntity
import dev.marzahn.money_cat.data.db.ExcludedTransactionEntity
import dev.marzahn.money_cat.data.db.LinkedTransactionRow
import dev.marzahn.money_cat.data.db.MoneyCatDatabase
import dev.marzahn.money_cat.data.db.OccurrenceOverrideEntity
import dev.marzahn.money_cat.data.db.TransactionLinkEntity
import dev.marzahn.money_cat.data.db.toBooked
import dev.marzahn.money_cat.data.db.toContracts
import dev.marzahn.money_cat.data.sync.LONDON
import dev.marzahn.money_cat.logic.calendar.HolidayCalendar
import dev.marzahn.money_cat.logic.detection.detect
import dev.marzahn.money_cat.logic.model.AmountChange
import dev.marzahn.money_cat.logic.model.AmountOrigin
import dev.marzahn.money_cat.logic.model.CategoryId
import dev.marzahn.money_cat.logic.model.Contract
import dev.marzahn.money_cat.logic.model.ContractId
import dev.marzahn.money_cat.logic.model.ContractPart
import dev.marzahn.money_cat.logic.model.Direction
import dev.marzahn.money_cat.logic.model.Frequency
import dev.marzahn.money_cat.logic.model.IntervalUnit
import dev.marzahn.money_cat.logic.model.LAST_DAY_OF_MONTH
import dev.marzahn.money_cat.logic.model.LinkSource
import dev.marzahn.money_cat.logic.model.PartId
import dev.marzahn.money_cat.logic.model.Pence
import dev.marzahn.money_cat.logic.model.Schedule
import dev.marzahn.money_cat.logic.model.SuggestionId
import dev.marzahn.money_cat.logic.model.TransactionId
import dev.marzahn.money_cat.logic.schedule.occurrences
import kotlin.math.abs
import kotlin.time.Clock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn

class ContractRepository(
  private val db: MoneyCatDatabase,
  private val suggestions: SuggestionStore,
  private val clock: Clock,
  private val calendar: HolidayCalendar = HolidayCalendar(),
) {
  private val dao get() = db.contractDao()

  fun observe(): Flow<List<Contract>> =
    combine(dao.observeContracts(), dao.observeParts(), dao.observeAmountChanges(), ::toContracts).flowOn(Dispatchers.Default)

  fun observeLinked(): Flow<List<LinkedTransactionRow>> = db.linkDao().observeLinked()

  fun observeExcluded(): Flow<List<ExcludedTransactionEntity>> = db.linkDao().observeExclusions()

  suspend fun all(): List<Contract> = toContracts(dao.contracts(), dao.parts(), dao.amountChanges())

  suspend fun acceptSuggestion(id: SuggestionId): ContractId? = db.write {
    val stored = suggestions.get(id) ?: return@write null
    val contract = stored.suggestion.contract
    val contractId = insertContract(contract.name, contract.categoryId, contract.direction, ContractOrigin.DETECTED)
    val partIds = insertParts(contractId, contract.parts)
    db.linkDao().upsert(
      stored.suggestion.basis.map { TransactionLinkEntity(it.transactionId.value, partIds[it.partIndex], LinkSource.USER) },
    )
    db.suggestionDao().delete(id.value)
    ContractId(contractId)
  }

  suspend fun dismissSuggestion(id: SuggestionId) = db.write {
    val stored = suggestions.get(id) ?: return@write
    db.suggestionDao().dismiss(
      DismissedSuggestionEntity(SuggestionStore.encodeFingerprint(stored.suggestion.fingerprint), clock.now()),
    )
    db.suggestionDao().delete(id.value)
  }

  suspend fun createFromTransactions(transactionIds: List<TransactionId>): ContractId? = db.write {
    val rows = db.transactionDao().byIds(transactionIds.map { it.value }).sortedBy { it.bookingDate }
    if (rows.isEmpty()) return@write null
    val direction = if (rows.last().amountPence < 0) Direction.OUT else Direction.IN
    val name = rows.first().cleanedText
    val booked = rows.map { it.toBooked().copy(cleanedText = name) }
    val parts = detect(booked, emptySet(), calendar).firstOrNull()?.contract?.parts
      ?: listOf(
        ContractPart(
          PartId(0), name, Schedule.monthly(rows.last().bookingDate), rows.first().bookingDate,
          listOf(AmountChange(rows.first().bookingDate, Pence(abs(rows.last().amountPence)), AmountOrigin.DETECTED)),
        ),
      )
    val contractId = insertContract(name, null, direction, ContractOrigin.MANUAL)
    val partIds = insertParts(contractId, parts)
    val stored = parts.mapIndexed { i, p -> p.copy(id = PartId(partIds[i])) }
    rows.forEach { db.linkDao().deleteExclusions(it.id) }
    db.linkDao().upsert(rows.map { TransactionLinkEntity(it.id, partFor(it.bookingDate, stored).value, LinkSource.USER) })
    refreshAutoAmounts(db, partIds.toSet())
    ContractId(contractId)
  }

  suspend fun rename(id: ContractId, name: String) = updateContract(id) { it.copy(name = name.trim()) }

  suspend fun setCategory(id: ContractId, categoryId: CategoryId?) = updateContract(id) { it.copy(categoryId = categoryId?.value) }

  suspend fun setSalary(id: ContractId, isSalary: Boolean) = db.write {
    val row = dao.contract(id.value) ?: return@write
    dao.updateContract(row.copy(isSalary = isSalary))
    if (isSalary) dao.clearOtherSalaryFlags(id.value)
  }

  suspend fun setAmount(partId: PartId, amount: Pence?) = db.write {
    val part = dao.part(partId.value) ?: return@write
    dao.updatePart(part.copy(amountAuto = amount == null))
    if (amount == null) {
      val lastPayment = db.linkDao().linked().filter { it.partId == part.id }.maxOfOrNull { it.bookingDate }
      dao.amountChanges()
        .filter { it.partId == part.id && it.origin == AmountOrigin.MANUAL && (lastPayment == null || it.effectiveFrom > lastPayment) }
        .forEach { dao.deleteAmountChange(it.id) }
      refreshAutoAmounts(db, setOf(part.id))
    } else {
      val today = clock.todayIn(LONDON)
      val existing = dao.amountChanges().firstOrNull { it.partId == part.id && it.effectiveFrom == today }
      dao.upsertAmountChange(
        AmountChangeEntity(id = existing?.id ?: 0, partId = part.id, effectiveFrom = today, amountPence = amount.value, origin = AmountOrigin.MANUAL),
      )
    }
  }

  suspend fun setFrequency(partId: PartId, frequency: Frequency) = db.write {
    val part = dao.part(partId.value) ?: return@write
    val anchor = db.linkDao().linked().filter { it.partId == part.id }.maxOfOrNull { it.bookingDate } ?: part.anchorDate
    val dayOfMonth = when (frequency.intervalUnit) {
      IntervalUnit.DAY, IntervalUnit.WEEK -> null
      IntervalUnit.MONTH, IntervalUnit.YEAR -> if (part.dayOfMonth == LAST_DAY_OF_MONTH) LAST_DAY_OF_MONTH else anchor.day
    }
    dao.updatePart(
      part.copy(
        intervalCount = frequency.intervalCount,
        intervalUnit = frequency.intervalUnit,
        anchorDate = anchor,
        dayOfMonth = dayOfMonth,
        excludedMonths = if (dayOfMonth == null) emptySet() else part.excludedMonths,
      ),
    )
  }

  suspend fun setSkippedMonths(partId: PartId, months: Set<Month>) = db.write {
    val part = dao.part(partId.value) ?: return@write
    dao.updatePart(part.copy(excludedMonths = months))
  }

  suspend fun renamePart(partId: PartId, label: String) = db.write {
    val part = dao.part(partId.value) ?: return@write
    dao.updatePart(part.copy(label = label.trim()))
  }

  suspend fun setCancelled(id: ContractId, cancelled: Boolean) = db.write {
    dao.endParts(id.value, if (cancelled) clock.todayIn(LONDON) else null)
  }

  suspend fun delete(id: ContractId) = db.write { dao.deleteContract(id.value) }

  suspend fun addPart(contractId: ContractId): PartId? = db.write {
    val first = dao.partsOf(contractId.value).firstOrNull() ?: return@write null
    val amount = dao.amountChanges().filter { it.partId == first.id }.maxByOrNull { it.effectiveFrom } ?: return@write null
    val today = clock.todayIn(LONDON)
    val id = dao.insertPart(first.copy(id = 0, label = "Part ${dao.partsOf(contractId.value).size + 1}", startDate = today, amountAuto = false))
    dao.insertAmountChange(AmountChangeEntity(partId = id, effectiveFrom = today, amountPence = amount.amountPence, origin = AmountOrigin.MANUAL))
    PartId(id)
  }

  suspend fun removePart(partId: PartId) = db.write {
    val part = dao.part(partId.value) ?: return@write
    if (dao.partsOf(part.contractId).size > 1) dao.deletePart(partId.value)
  }

  suspend fun overrideOccurrence(partId: PartId, nominalDate: LocalDate, newDate: LocalDate?, newAmount: Pence?) = db.write {
    dao.upsertOverride(OccurrenceOverrideEntity(partId.value, nominalDate, newDate, newAmount?.value, skipped = false))
  }

  suspend fun skipOccurrence(partId: PartId, nominalDate: LocalDate) = db.write {
    dao.upsertOverride(OccurrenceOverrideEntity(partId.value, nominalDate, null, null, skipped = true))
  }

  suspend fun link(transactionId: TransactionId, partId: PartId) = db.write {
    db.linkDao().deleteExclusions(transactionId.value)
    db.linkDao().upsert(listOf(TransactionLinkEntity(transactionId.value, partId.value, LinkSource.USER)))
    refreshAutoAmounts(db, setOf(partId.value))
  }

  suspend fun removeFromContract(transactionId: TransactionId) = db.write {
    val link = db.linkDao().linkFor(transactionId.value) ?: return@write
    db.linkDao().delete(transactionId.value)
    db.linkDao().insertExclusion(ExcludedTransactionEntity(transactionId.value, link.partId))
    refreshAutoAmounts(db, setOf(link.partId))
  }

  suspend fun recentPayments(partId: PartId, count: Int = 3): List<LinkedTransactionRow> =
    db.linkDao().linked().filter { it.partId == partId.value }.takeLast(count)

  private suspend fun updateContract(id: ContractId, change: (ContractEntity) -> ContractEntity) = db.write {
    val row = dao.contract(id.value) ?: return@write
    dao.updateContract(change(row))
  }

  private fun partFor(date: LocalDate, parts: List<ContractPart>): PartId {
    if (parts.size == 1) return parts.single().id
    val from = date.minus(10, DateTimeUnit.DAY)
    val to = date.plus(10, DateTimeUnit.DAY)
    return parts.mapNotNull { part ->
      occurrences(part, emptyList(), from, to, calendar).minOfOrNull { abs(it.actualDate.toEpochDays() - date.toEpochDays()) }?.let { part.id to it }
    }.minByOrNull { it.second }?.first ?: parts.first().id
  }

  private suspend fun insertContract(name: String, categoryId: CategoryId?, direction: Direction, origin: ContractOrigin): Long =
    dao.insertContract(
      ContractEntity(
        name = name,
        categoryId = categoryId?.value,
        direction = direction,
        isSalary = false,
        origin = origin,
        createdAt = clock.now(),
      ),
    )

  private suspend fun insertParts(contractId: Long, parts: List<ContractPart>): List<Long> = parts.map { part ->
    val s = part.schedule
    val id = dao.insertPart(
      ContractPartEntity(
        contractId = contractId,
        label = part.label,
        intervalCount = s.intervalCount,
        intervalUnit = s.intervalUnit,
        anchorDate = s.anchor,
        dayOfMonth = s.dayOfMonth,
        excludedMonths = s.excludedMonths,
        shift = s.shift,
        startDate = part.startDate,
        endDate = s.endDate,
      ),
    )
    part.amounts.forEach {
      dao.insertAmountChange(AmountChangeEntity(partId = id, effectiveFrom = it.effectiveFrom, amountPence = it.amount.value, origin = it.origin))
    }
    id
  }
}

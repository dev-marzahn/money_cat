package dev.marzahn.money_cat.data.repo

import dev.marzahn.money_cat.data.db.Converters
import dev.marzahn.money_cat.data.db.MoneyCatDatabase
import dev.marzahn.money_cat.data.db.SuggestionEntity
import dev.marzahn.money_cat.data.db.toBooked
import dev.marzahn.money_cat.logic.calendar.HolidayCalendar
import dev.marzahn.money_cat.logic.detection.BasisTransaction
import dev.marzahn.money_cat.logic.detection.Fingerprint
import dev.marzahn.money_cat.logic.detection.Suggestion
import dev.marzahn.money_cat.logic.detection.detect
import dev.marzahn.money_cat.logic.model.AmountChange
import dev.marzahn.money_cat.logic.model.AmountOrigin
import dev.marzahn.money_cat.logic.model.Contract
import dev.marzahn.money_cat.logic.model.ContractId
import dev.marzahn.money_cat.logic.model.ContractPart
import dev.marzahn.money_cat.logic.model.Direction
import dev.marzahn.money_cat.logic.model.IntervalUnit
import dev.marzahn.money_cat.logic.model.PartId
import dev.marzahn.money_cat.logic.model.Pence
import dev.marzahn.money_cat.logic.model.Schedule
import dev.marzahn.money_cat.logic.model.ShiftRule
import dev.marzahn.money_cat.logic.model.SuggestionId
import dev.marzahn.money_cat.logic.model.TransactionId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

data class SuggestionPayments(
  val basis: List<Pair<dev.marzahn.money_cat.data.db.BankTransactionEntity, Int>>,
  val leftOut: List<dev.marzahn.money_cat.data.db.BankTransactionEntity>,
)

data class StoredSuggestion(val id: SuggestionId, val suggestion: Suggestion)

class SuggestionStore(private val db: MoneyCatDatabase) {
  fun observe(): Flow<List<StoredSuggestion>> =
    db.suggestionDao().observeAll().map { rows -> rows.map { it.decode() } }.flowOn(Dispatchers.Default)

  suspend fun all(): List<StoredSuggestion> = db.suggestionDao().all().map { it.decode() }

  suspend fun payments(suggestion: Suggestion): SuggestionPayments {
    val partOf = suggestion.basis.associate { it.transactionId.value to it.partIndex }
    val basis = db.transactionDao().byIds(partOf.keys.toList()).sortedByDescending { it.bookingDate }
    val names = basis.map { it.cleanedText }.toSet()
    val out = suggestion.contract.direction == Direction.OUT
    val leftOut = db.transactionDao().unlinkedBooked()
      .filter { it.cleanedText in names && (it.amountPence < 0) == out && it.id !in partOf }
      .sortedByDescending { it.bookingDate }
    return SuggestionPayments(basis.map { it to partOf.getValue(it.id) }, leftOut)
  }

  suspend fun get(id: SuggestionId): StoredSuggestion? = db.suggestionDao().byId(id.value)?.decode()

  suspend fun replaceFromDetection(calendar: HolidayCalendar, today: LocalDate): List<StoredSuggestion> = db.write {
    val dao = db.suggestionDao()
    val unlinked = db.transactionDao().unlinkedBooked().map { it.toBooked() }
    val dismissed = dao.dismissedFingerprints().mapNotNull { decodeFingerprint(it) }.toSet()
    val detected = detect(unlinked, dismissed, calendar, today)
    val existing = dao.all().associateBy { it.fingerprint }
    for (suggestion in detected) {
      val key = encodeFingerprint(suggestion.fingerprint)
      dao.upsert(
        SuggestionEntity(
          id = existing[key]?.id ?: 0,
          fingerprint = key,
          proposalJson = json.encodeToString(ProposalDto.serializer(), suggestion.contract.toDto()),
          basisTransactionIdsJson = json.encodeToString(
            kotlinx.serialization.builtins.ListSerializer(BasisDto.serializer()),
            suggestion.basis.map { BasisDto(it.transactionId.value, it.partIndex) },
          ),
        ),
      )
    }
    dao.deleteAllExcept(detected.map { encodeFingerprint(it.fingerprint) })
    dao.all().map { it.decode() }
  }

  companion object {
    private val json = Json { ignoreUnknownKeys = true }

    fun encodeFingerprint(f: Fingerprint) = "${f.cleanedText}|${f.direction}|${f.intervalCount}|${f.intervalUnit}"

    fun decodeFingerprint(text: String): Fingerprint? {
      val parts = text.split("|")
      if (parts.size < 4) return null
      val (count, unit) = parts.takeLast(2)
      val direction = parts[parts.size - 3]
      return runCatching {
        Fingerprint(
          parts.dropLast(3).joinToString("|"),
          Direction.valueOf(direction),
          count.toInt(),
          IntervalUnit.valueOf(unit),
        )
      }.getOrNull()
    }

    private fun SuggestionEntity.decode(): StoredSuggestion {
      val proposal = json.decodeFromString(ProposalDto.serializer(), proposalJson)
      val basis = json.decodeFromString(kotlinx.serialization.builtins.ListSerializer(BasisDto.serializer()), basisTransactionIdsJson)
      return StoredSuggestion(
        SuggestionId(id),
        Suggestion(
          fingerprint = checkNotNull(decodeFingerprint(fingerprint)),
          contract = proposal.toContract(),
          basis = basis.map { BasisTransaction(TransactionId(it.transactionId), it.partIndex) },
        ),
      )
    }
  }
}

@Serializable
private data class BasisDto(val transactionId: Long, val partIndex: Int)

@Serializable
private data class AmountDto(val effectiveFrom: String, val pence: Long, val origin: String)

@Serializable
private data class PartDto(
  val label: String,
  val intervalCount: Int,
  val intervalUnit: String,
  val anchor: String,
  val dayOfMonth: Int?,
  val excludedMonths: Int,
  val shift: String,
  val startDate: String,
  val amounts: List<AmountDto>,
)

@Serializable
private data class ProposalDto(val name: String, val direction: String, val parts: List<PartDto>)

private fun Contract.toDto() = ProposalDto(
  name,
  direction.name,
  parts.map { part ->
    val s = part.schedule
    PartDto(
      part.label, s.intervalCount, s.intervalUnit.name, s.anchor.toString(), s.dayOfMonth,
      Converters.monthsToBits(s.excludedMonths), s.shift.name, part.startDate.toString(),
      part.amounts.map { AmountDto(it.effectiveFrom.toString(), it.amount.value, it.origin.name) },
    )
  },
)

private fun ProposalDto.toContract() = Contract(
  id = ContractId(0),
  name = name,
  categoryId = null,
  direction = Direction.valueOf(direction),
  isSalary = false,
  parts = parts.mapIndexed { index, p ->
    ContractPart(
      id = PartId(index.toLong()),
      label = p.label,
      schedule = Schedule(
        intervalCount = p.intervalCount,
        intervalUnit = IntervalUnit.valueOf(p.intervalUnit),
        anchor = LocalDate.parse(p.anchor),
        dayOfMonth = p.dayOfMonth,
        excludedMonths = Converters.bitsToMonths(p.excludedMonths),
        shift = ShiftRule.valueOf(p.shift),
      ),
      startDate = LocalDate.parse(p.startDate),
      amounts = p.amounts.map { AmountChange(LocalDate.parse(it.effectiveFrom), Pence(it.pence), AmountOrigin.valueOf(it.origin)) },
    )
  },
)

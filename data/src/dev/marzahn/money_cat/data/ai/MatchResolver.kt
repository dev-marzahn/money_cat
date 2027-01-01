package dev.marzahn.money_cat.data.ai

import dev.marzahn.money_cat.data.db.JevMatchRejectionEntity
import dev.marzahn.money_cat.data.db.MoneyCatDatabase
import dev.marzahn.money_cat.data.db.TransactionLinkEntity
import dev.marzahn.money_cat.data.db.toBooked
import dev.marzahn.money_cat.data.db.toContracts
import dev.marzahn.money_cat.data.db.toOverride
import dev.marzahn.money_cat.data.repo.refreshAutoAmounts
import dev.marzahn.money_cat.logic.calendar.HolidayCalendar
import dev.marzahn.money_cat.logic.matching.MatchContext
import dev.marzahn.money_cat.logic.matching.matchBooked
import dev.marzahn.money_cat.logic.model.LinkSource
import dev.marzahn.money_cat.logic.model.PartId
import dev.marzahn.money_cat.logic.model.TransactionId
import dev.marzahn.money_cat.logic.model.toDecimalString

private const val CLEAR_NO = 0.2

class MatchResolver(private val db: MoneyCatDatabase, private val jev: JevClient?, private val calendar: HolidayCalendar) {
  suspend fun resolve(): Int {
    val jev = jev ?: return 0
    val contractDao = db.contractDao()
    val contracts = toContracts(contractDao.contracts(), contractDao.parts(), contractDao.amountChanges())
    if (contracts.isEmpty()) return 0
    val linkDao = db.linkDao()
    val linkedRows = linkDao.linked()
    val linked = linkedRows.groupBy({ PartId(it.partId) }, { it.toBooked() })
    val rejections = linkDao.neverMatch().map { TransactionId(it.transactionId) to PartId(it.partId) }.toSet()
    val unclear = matchBooked(
      db.transactionDao().unlinkedBooked().map { it.toBooked() },
      MatchContext(contracts, contractDao.overrides().map { it.toOverride() }, linked, calendar),
      rejections,
    ).unclear
    val names = contracts.flatMap { c -> c.parts.map { it.id to c.name } }.toMap()
    var created = 0
    val linkedNow = mutableSetOf<TransactionId>()
    for (candidate in unclear) {
      if (candidate.transaction.id in linkedNow) continue
      val history = linked[candidate.partId].orEmpty().takeLast(3)
        .joinToString("; ") { "${it.date} £${it.amount.toDecimalString().removePrefix("-")} ${it.cleanedText}" }
      val tx = candidate.transaction
      val yes = jev.yesNo(
        question = "Does this transaction belong to the recurring payment \"${names[candidate.partId]}\"?",
        context = "Transaction: ${tx.date} £${tx.amount.toDecimalString().removePrefix("-")} ${tx.cleanedText}. Previous payments: $history",
      ) ?: continue
      when {
        yes >= JevThresholds.MATCH -> db.write {
          if (linkDao.linkFor(tx.id.value) == null) {
            linkDao.upsert(listOf(TransactionLinkEntity(tx.id.value, candidate.partId.value, LinkSource.JEV)))
            refreshAutoAmounts(db, setOf(candidate.partId.value))
            linkedNow += tx.id
            created++
          }
        }
        yes < CLEAR_NO -> linkDao.insertRejection(JevMatchRejectionEntity(tx.id.value, candidate.partId.value))
      }
    }
    return created
  }
}

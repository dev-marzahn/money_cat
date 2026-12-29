package dev.marzahn.money_cat.logic.matching

import dev.marzahn.money_cat.logic.calendar.HolidayCalendar
import dev.marzahn.money_cat.logic.detection.DetectionThresholds
import dev.marzahn.money_cat.logic.model.Contract
import dev.marzahn.money_cat.logic.model.ContractPart
import dev.marzahn.money_cat.logic.model.LinkSource
import dev.marzahn.money_cat.logic.model.OccurrenceOverride
import dev.marzahn.money_cat.logic.model.PartId
import dev.marzahn.money_cat.logic.model.PendingMatch
import dev.marzahn.money_cat.logic.model.Pence
import dev.marzahn.money_cat.logic.model.TransactionId
import dev.marzahn.money_cat.logic.model.TransactionLink
import dev.marzahn.money_cat.logic.model.Txn
import dev.marzahn.money_cat.logic.schedule.EARLY_PAYMENT_DAYS
import dev.marzahn.money_cat.logic.schedule.Occurrence
import dev.marzahn.money_cat.logic.schedule.openOccurrences
import dev.marzahn.money_cat.logic.schedule.paidThrough
import kotlin.math.abs
import kotlin.math.max
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

data class MatchContext(
  val contracts: List<Contract>,
  val overrides: List<OccurrenceOverride>,
  val linked: Map<PartId, List<Txn>>,
  val calendar: HolidayCalendar,
)

data class Candidate(val transaction: Txn.Booked, val partId: PartId)

data class MatchResult(val clear: List<TransactionLink>, val unclear: List<Candidate>)

fun matchBooked(
  unlinked: List<Txn.Booked>,
  context: MatchContext,
  rejections: Set<Pair<TransactionId, PartId>>,
): MatchResult {
  val clear = mutableListOf<TransactionLink>()
  val unclear = mutableListOf<Candidate>()
  val matcher = RunningMatcher(context)
  for (tx in unlinked.sortedWith(compareBy({ it.date }, { it.id.value }))) {
    val candidates = matcher.candidates(tx).filter { (tx.id to it.id) !in rejections }
    val partId = matcher.clearMatch(tx, candidates)
    if (partId != null) {
      clear += TransactionLink(tx.id, partId, LinkSource.AUTO)
    } else {
      unclear += candidates.filter { !withinTolerance(tx.amount, it.currentAmount) }
        .map { Candidate(tx, it.id) }
    }
  }
  return MatchResult(clear, unclear)
}

fun matchPending(pending: List<Txn.Pending>, context: MatchContext): List<PendingMatch> {
  val matcher = RunningMatcher(context)
  return pending.sortedWith(compareBy({ it.date }, { it.pendingKey })).mapNotNull { tx ->
    matcher.clearMatch(tx, matcher.candidates(tx))?.let { PendingMatch(tx.pendingKey, it) }
  }
}

fun withinTolerance(amount: Pence, partAmount: Pence): Boolean {
  val tolerance = max(
    (partAmount.value * DetectionThresholds.MATCH_TOLERANCE_PERCENT + 50) / 100,
    DetectionThresholds.MATCH_TOLERANCE_MIN_PENCE,
  )
  return abs(abs(amount.value) - partAmount.value) <= tolerance
}

private class RunningMatcher(private val context: MatchContext) {
  private val parts = context.contracts.flatMap { contract -> contract.parts.map { it to contract } }
  private val linkedDates = context.linked.mapValues { (_, txns) -> txns.map { it.date }.toMutableList() }
    .toMutableMap()
  private val linkedTexts = context.contracts.associate { contract ->
    contract.id to contract.parts.flatMap { context.linked[it.id].orEmpty() }.map { it.cleanedText }.toSet()
  }

  fun candidates(tx: Txn): List<ContractPart> = parts
    .filter { (part, contract) ->
      contract.direction == tx.direction &&
        (part.schedule.endDate == null || part.schedule.endDate >= tx.date) &&
        tx.cleanedText in linkedTexts[contract.id].orEmpty()
    }
    .map { it.first }

  fun clearMatch(tx: Txn, candidates: List<ContractPart>): PartId? {
    val cover = tx.date.plus(EARLY_PAYMENT_DAYS, DateTimeUnit.DAY)
    val best = candidates.filter { withinTolerance(tx.amount, it.currentAmount) }
      .mapNotNull { part -> oldestOpen(part, tx.date, cover)?.let { part to it } }
      .minWithOrNull(compareBy({ it.second.actualDate }, { it.first.id.value }))
      ?: return null
    linkedDates.getOrPut(best.first.id) { mutableListOf() } += tx.date
    return best.first.id
  }

  private fun oldestOpen(part: ContractPart, today: LocalDate, cover: LocalDate): Occurrence? {
    val paid = paidThrough(part, linkedDates[part.id].orEmpty(), context.overrides, context.calendar)
    return openOccurrences(part, context.overrides, paid, today, cover, context.calendar).firstOrNull()
  }
}

package dev.marzahn.money_cat.logic

import dev.marzahn.money_cat.logic.calendar.HolidayCalendar
import dev.marzahn.money_cat.logic.matching.Candidate
import dev.marzahn.money_cat.logic.matching.MatchContext
import dev.marzahn.money_cat.logic.matching.matchBooked
import dev.marzahn.money_cat.logic.matching.matchPending
import dev.marzahn.money_cat.logic.model.AmountChange
import dev.marzahn.money_cat.logic.model.AmountOrigin
import dev.marzahn.money_cat.logic.model.Contract
import dev.marzahn.money_cat.logic.model.ContractId
import dev.marzahn.money_cat.logic.model.ContractPart
import dev.marzahn.money_cat.logic.model.Direction
import dev.marzahn.money_cat.logic.model.LinkSource
import dev.marzahn.money_cat.logic.model.PartId
import dev.marzahn.money_cat.logic.model.PendingMatch
import dev.marzahn.money_cat.logic.model.Pence
import dev.marzahn.money_cat.logic.model.Schedule
import dev.marzahn.money_cat.logic.model.ShiftRule
import dev.marzahn.money_cat.logic.model.TransactionId
import dev.marzahn.money_cat.logic.model.TransactionLink
import dev.marzahn.money_cat.logic.model.Txn
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.datetime.LocalDate

class MatcherTest {
  private val calendar = HolidayCalendar()

  private fun d(y: Int, m: Int, day: Int) = LocalDate(y, m, day)

  private fun booked(id: Long, date: LocalDate, pence: Long, text: String = "NETFLIX") =
    Txn.Booked(TransactionId(id), date, Pence(pence), text)

  private val netflix = Contract(
    ContractId(1), "Netflix", null, Direction.OUT, isSalary = false,
    parts = listOf(
      ContractPart(
        PartId(1), "Netflix", Schedule.monthly(d(2026, 1, 10), ShiftRule.NONE), d(2026, 1, 10),
        listOf(AmountChange(d(2026, 1, 10), Pence(1099), AmountOrigin.DETECTED)),
      ),
    ),
  )

  private val history = listOf(booked(1, d(2026, 1, 10), -1099), booked(2, d(2026, 2, 10), -1099))

  private fun context(contracts: List<Contract> = listOf(netflix), linked: List<Txn> = history) = MatchContext(
    contracts = contracts,
    overrides = emptyList(),
    linked = mapOf(PartId(1) to linked),
    calendar = calendar,
  )

  @Test
  fun sameTextAmountAndDueDateIsAClearMatch() {
    val result = matchBooked(listOf(booked(3, d(2026, 3, 10), -1099)), context(), emptySet())
    assertEquals(listOf(TransactionLink(TransactionId(3), PartId(1), LinkSource.AUTO)), result.clear)
    assertEquals(emptyList(), result.unclear)
  }

  @Test
  fun earlyPaymentWithinThreeDaysMatches() {
    val result = matchBooked(listOf(booked(3, d(2026, 3, 7), -1150)), context(), emptySet())
    assertEquals(1, result.clear.size)
  }

  @Test
  fun paymentInTheMonthAfterItWasDueMatches() {
    val result = matchBooked(listOf(booked(3, d(2026, 4, 2), -1099)), context(), emptySet())
    assertEquals(1, result.clear.size)
  }

  @Test
  fun paymentTooEarlyForAnyDueDateIsNotMatched() {
    val result = matchBooked(listOf(booked(3, d(2026, 2, 20), -1099)), context(), emptySet())
    assertEquals(emptyList(), result.clear)
  }

  @Test
  fun amountOutsideTheToleranceIsUnclear() {
    val tx = booked(3, d(2026, 3, 10), -1350)
    val result = matchBooked(listOf(tx), context(), emptySet())
    assertEquals(emptyList(), result.clear)
    assertEquals(listOf(Candidate(tx, PartId(1))), result.unclear)
  }

  @Test
  fun rejectedPairIsNotAskedAgain() {
    val tx = booked(3, d(2026, 3, 10), -1350)
    val result = matchBooked(listOf(tx), context(), setOf(TransactionId(3) to PartId(1)))
    assertEquals(emptyList(), result.unclear)
  }

  @Test
  fun otherTextOrDirectionIsIgnored() {
    val result = matchBooked(
      listOf(booked(3, d(2026, 3, 10), -1099, "SPOTIFY"), booked(4, d(2026, 3, 10), 1099)),
      context(),
      emptySet(),
    )
    assertEquals(emptyList(), result.clear)
    assertEquals(emptyList(), result.unclear)
  }

  @Test
  fun twoPaymentsInOneBatchSettleConsecutiveDueDates() {
    val result = matchBooked(
      listOf(booked(4, d(2026, 4, 10), -1099), booked(3, d(2026, 3, 10), -1099), booked(5, d(2026, 4, 11), -1099)),
      context(),
      emptySet(),
    )
    assertEquals(listOf(TransactionId(3), TransactionId(4)), result.clear.map { it.transactionId })
  }

  @Test
  fun endedPartIsNotACandidate() {
    val ended = netflix.copy(
      parts = netflix.parts.map { it.copy(schedule = it.schedule.copy(endDate = d(2026, 2, 28))) },
    )
    val result = matchBooked(listOf(booked(3, d(2026, 3, 10), -1099)), context(listOf(ended)), emptySet())
    assertEquals(emptyList(), result.clear)
  }

  @Test
  fun aPartWithoutLinksOfItsOwnMatchesOnTheContractsTexts() {
    val old = netflix.parts.single().let { it.copy(schedule = it.schedule.copy(endDate = d(2026, 2, 28))) }
    val new = old.copy(id = PartId(2), schedule = Schedule.monthly(d(2026, 3, 20), ShiftRule.NONE), startDate = d(2026, 3, 1))
    val edited = netflix.copy(parts = listOf(old, new))
    val result = matchBooked(listOf(booked(3, d(2026, 3, 20), -1099)), context(listOf(edited)), emptySet())
    assertEquals(listOf(TransactionLink(TransactionId(3), PartId(2), LinkSource.AUTO)), result.clear)
  }

  @Test
  fun aTransactionRemovedFromTheContractIsNotMatchedAgain() {
    val result = matchBooked(listOf(booked(3, d(2026, 3, 10), -1099)), context(), setOf(TransactionId(3) to PartId(1)))
    assertEquals(emptyList(), result.clear)
  }

  @Test
  fun pendingPaymentMatchesTheSameWay() {
    val pending = Txn.Pending("p1", d(2026, 3, 9), Pence(-1099), "NETFLIX")
    assertEquals(listOf(PendingMatch("p1", PartId(1))), matchPending(listOf(pending), context()))
  }
}

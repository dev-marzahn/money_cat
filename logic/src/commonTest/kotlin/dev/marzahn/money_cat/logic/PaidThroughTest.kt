package dev.marzahn.money_cat.logic

import dev.marzahn.money_cat.logic.calendar.HolidayCalendar
import dev.marzahn.money_cat.logic.model.AmountChange
import dev.marzahn.money_cat.logic.model.AmountOrigin
import dev.marzahn.money_cat.logic.model.ContractPart
import dev.marzahn.money_cat.logic.model.PartId
import dev.marzahn.money_cat.logic.model.Pence
import dev.marzahn.money_cat.logic.model.Schedule
import dev.marzahn.money_cat.logic.model.ShiftRule
import dev.marzahn.money_cat.logic.schedule.openOccurrences
import dev.marzahn.money_cat.logic.schedule.paidThrough
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.datetime.LocalDate

class PaidThroughTest {
  private val calendar = HolidayCalendar()

  private fun d(y: Int, m: Int, day: Int) = LocalDate(y, m, day)

  private val rent = ContractPart(
    PartId(1),
    "Rent",
    Schedule.monthly(d(2026, 1, 15), ShiftRule.NONE),
    startDate = d(2026, 1, 15),
    amounts = listOf(AmountChange(d(2026, 1, 15), Pence(80000), AmountOrigin.DETECTED)),
  )

  @Test
  fun paymentTwoDaysEarlyCoversTheComingDueDate() {
    assertEquals(d(2026, 3, 15), paidThrough(rent, listOf(d(2026, 3, 13)), emptyList(), calendar))
  }

  @Test
  fun paymentTenDaysLateClearsTheOverdueOccurrence() {
    val paid = paidThrough(rent, listOf(d(2026, 2, 15), d(2026, 3, 25)), emptyList(), calendar)
    assertEquals(d(2026, 3, 15), paid)
    val open = openOccurrences(rent, emptyList(), paid, today = d(2026, 3, 26), to = d(2026, 4, 30), calendar)
    assertEquals(listOf(d(2026, 4, 15)), open.map { it.nominalDate })
  }

  @Test
  fun threeStackedOverdueOccurrencesClearWithOnePayment() {
    val before = paidThrough(rent, listOf(d(2026, 1, 15)), emptyList(), calendar)
    val stacked = openOccurrences(rent, emptyList(), before, today = d(2026, 4, 20), to = d(2026, 4, 30), calendar)
    assertEquals(listOf(d(2026, 2, 15), d(2026, 3, 15), d(2026, 4, 15)), stacked.map { it.nominalDate })

    val after = paidThrough(rent, listOf(d(2026, 1, 15), d(2026, 4, 20)), emptyList(), calendar)
    val open = openOccurrences(rent, emptyList(), after, today = d(2026, 4, 21), to = d(2026, 5, 31), calendar)
    assertEquals(listOf(d(2026, 5, 15)), open.map { it.nominalDate })
  }

  @Test
  fun firstPaymentAfterAWeekendNominalDateStillCounts() {
    val part = rent.copy(schedule = Schedule.monthly(d(2026, 11, 1)), startDate = d(2026, 11, 2))
    assertEquals(d(2026, 11, 1), paidThrough(part, listOf(d(2026, 11, 2)), emptyList(), calendar))
  }

  @Test
  fun noLinkedTransactionsMeansNothingIsPaid() {
    assertEquals(null, paidThrough(rent, emptyList(), emptyList(), calendar))
  }

  @Test
  fun endedPartHasNoOverdueOccurrences() {
    val ended = rent.copy(schedule = rent.schedule.copy(endDate = d(2026, 4, 14)))
    val open = openOccurrences(ended, emptyList(), d(2026, 1, 15), today = d(2026, 4, 20), to = d(2026, 12, 31), calendar)
    assertEquals(emptyList(), open)
  }
}

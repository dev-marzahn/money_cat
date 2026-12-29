package dev.marzahn.money_cat.logic

import dev.marzahn.money_cat.logic.calendar.HolidayCalendar
import dev.marzahn.money_cat.logic.model.AmountChange
import dev.marzahn.money_cat.logic.model.AmountOrigin
import dev.marzahn.money_cat.logic.model.ContractPart
import dev.marzahn.money_cat.logic.model.IntervalUnit
import dev.marzahn.money_cat.logic.model.OccurrenceOverride
import dev.marzahn.money_cat.logic.model.PartId
import dev.marzahn.money_cat.logic.model.Pence
import dev.marzahn.money_cat.logic.model.Schedule
import dev.marzahn.money_cat.logic.model.ShiftRule
import dev.marzahn.money_cat.logic.schedule.occurrences
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month

class OccurrencesTest {
  private val calendar = HolidayCalendar()

  private fun part(
    schedule: Schedule,
    start: LocalDate = schedule.anchor,
    amounts: List<AmountChange> = listOf(AmountChange(start, Pence(1000), AmountOrigin.DETECTED)),
  ) = ContractPart(PartId(1), "Main", schedule, start, amounts)

  private fun d(y: Int, m: Int, day: Int) = LocalDate(y, m, day)

  @Test
  fun day31InA30DayMonthUsesTheLastDay() {
    val p = part(Schedule.monthly(d(2026, 1, 31), ShiftRule.NONE))
    val dates = occurrences(p, emptyList(), d(2026, 1, 1), d(2026, 5, 31), calendar).map { it.actualDate }
    assertEquals(listOf(d(2026, 1, 31), d(2026, 2, 28), d(2026, 3, 31), d(2026, 4, 30), d(2026, 5, 31)), dates)
  }

  @Test
  fun yearlyOn29FebruaryFallsOn28thInOtherYears() {
    val p = part(Schedule.yearly(d(2028, 2, 29), ShiftRule.NONE))
    val dates = occurrences(p, emptyList(), d(2028, 1, 1), d(2030, 12, 31), calendar).map { it.actualDate }
    assertEquals(listOf(d(2028, 2, 29), d(2029, 2, 28), d(2030, 2, 28)), dates)
  }

  @Test
  fun lastWorkingDayMovesBackOverWeekendsAndHolidays() {
    val p = part(Schedule.lastWorkingDay(d(2026, 1, 30)))
    val dates = occurrences(p, emptyList(), d(2026, 1, 1), d(2026, 5, 31), calendar).map { it.actualDate }
    assertEquals(listOf(d(2026, 1, 30), d(2026, 2, 27), d(2026, 3, 31), d(2026, 4, 30), d(2026, 5, 29)), dates)
  }

  @Test
  fun fourWeeklyStepsTwentyEightDays() {
    val p = part(Schedule.fourWeekly(d(2026, 1, 2)))
    val dates = occurrences(p, emptyList(), d(2026, 1, 1), d(2026, 3, 31), calendar).map { it.actualDate }
    assertEquals(listOf(d(2026, 1, 2), d(2026, 1, 30), d(2026, 2, 27), d(2026, 3, 27)), dates)
  }

  @Test
  fun weekendPaymentMovesToNextWorkingDay() {
    val p = part(Schedule.monthly(d(2026, 1, 1)))
    val occ = occurrences(p, emptyList(), d(2026, 11, 1), d(2026, 11, 30), calendar).single()
    assertEquals(d(2026, 11, 2), occ.actualDate)
    assertEquals(d(2026, 11, 1), occ.nominalDate)
    assertEquals(d(2026, 11, 1), occ.provenance.shiftedFrom)
  }

  @Test
  fun bankHolidaySalaryMovesToPreviousWorkingDayAndNamesTheHoliday() {
    val p = part(Schedule(1, IntervalUnit.MONTH, d(2026, 1, 25), 25, shift = ShiftRule.PREVIOUS_WORKING_DAY))
    val occ = occurrences(p, emptyList(), d(2026, 12, 1), d(2026, 12, 31), calendar).single()
    assertEquals(d(2026, 12, 24), occ.actualDate)
    assertEquals("Christmas Day", occ.provenance.holidayName)
  }

  @Test
  fun councilTaxSkipsFebruaryAndMarch() {
    val p = part(Schedule.monthlyExcluding(d(2026, 5, 1), setOf(Month.FEBRUARY, Month.MARCH), ShiftRule.NONE))
    val months = occurrences(p, emptyList(), d(2026, 5, 1), d(2027, 4, 30), calendar).map { it.nominalDate.month }
    assertEquals(
      listOf(Month.MAY, Month.JUNE, Month.JULY, Month.AUGUST, Month.SEPTEMBER, Month.OCTOBER, Month.NOVEMBER,
        Month.DECEMBER, Month.JANUARY, Month.APRIL),
      months,
    )
  }

  @Test
  fun amountChangesInTheMiddleOfTheRange() {
    val p = part(
      Schedule.monthly(d(2026, 1, 15), ShiftRule.NONE),
      amounts = listOf(
        AmountChange(d(2026, 1, 15), Pence(1000), AmountOrigin.DETECTED),
        AmountChange(d(2026, 3, 1), Pence(1200), AmountOrigin.MANUAL),
      ),
    )
    val amounts = occurrences(p, emptyList(), d(2026, 1, 1), d(2026, 4, 30), calendar).map { it.amount.value }
    assertEquals(listOf(1000L, 1000L, 1200L, 1200L), amounts)
  }

  @Test
  fun overrideMovesAPaymentAcrossTheRangeStart() {
    val p = part(Schedule.monthly(d(2026, 1, 15), ShiftRule.NONE))
    val moved = OccurrenceOverride(PartId(1), d(2026, 3, 15), newDate = d(2026, 2, 27), newAmount = Pence(500))
    val occ = occurrences(p, listOf(moved), d(2026, 2, 20), d(2026, 3, 31), calendar)
    assertEquals(listOf(d(2026, 2, 27)), occ.map { it.actualDate })
    assertEquals(Pence(500), occ.single().amount)
    assertEquals(true, occ.single().provenance.overridden)
  }

  @Test
  fun skippedOccurrenceIsDropped() {
    val p = part(Schedule.monthly(d(2026, 1, 15), ShiftRule.NONE))
    val skip = OccurrenceOverride(PartId(1), d(2026, 2, 15), skipped = true)
    val dates = occurrences(p, listOf(skip), d(2026, 1, 1), d(2026, 3, 31), calendar).map { it.nominalDate }
    assertEquals(listOf(d(2026, 1, 15), d(2026, 3, 15)), dates)
  }

  @Test
  fun shiftAcrossTheRangeStartIsFilteredByActualDate() {
    val p = part(Schedule.monthly(d(2026, 1, 1)))
    val dates = occurrences(p, emptyList(), d(2026, 11, 2), d(2026, 11, 30), calendar).map { it.actualDate }
    assertEquals(listOf(d(2026, 11, 2)), dates)
  }

  @Test
  fun startAndEndDatesCompareWithTheNominalDate() {
    val p = part(Schedule.monthly(d(2026, 1, 15), ShiftRule.NONE).copy(endDate = d(2026, 4, 15)), start = d(2026, 2, 1))
    val dates = occurrences(p, emptyList(), d(2025, 1, 1), d(2026, 12, 31), calendar).map { it.nominalDate }
    assertEquals(listOf(d(2026, 2, 15), d(2026, 3, 15), d(2026, 4, 15)), dates)
  }

  @Test
  fun anchorInTheFutureStepsBackwards() {
    val p = part(Schedule.weekly(d(2026, 3, 6)), start = d(2026, 1, 1))
    val dates = occurrences(p, emptyList(), d(2026, 2, 14), d(2026, 2, 28), calendar).map { it.nominalDate }
    assertEquals(listOf(d(2026, 2, 20), d(2026, 2, 27)), dates)
  }
}

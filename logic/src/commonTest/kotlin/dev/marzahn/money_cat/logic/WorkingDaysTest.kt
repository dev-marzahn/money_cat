package dev.marzahn.money_cat.logic

import dev.marzahn.money_cat.logic.calendar.HolidayCalendar
import dev.marzahn.money_cat.logic.calendar.isWorkingDay
import dev.marzahn.money_cat.logic.calendar.nextWorkingDay
import dev.marzahn.money_cat.logic.calendar.previousWorkingDay
import dev.marzahn.money_cat.logic.calendar.shift
import dev.marzahn.money_cat.logic.model.ShiftRule
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDate

class WorkingDaysTest {
  private val calendar = HolidayCalendar()

  @Test
  fun weekendsAndHolidaysAreNotWorkingDays() {
    assertFalse(calendar.isWorkingDay(LocalDate(2026, 11, 7)))
    assertFalse(calendar.isWorkingDay(LocalDate(2026, 12, 25)))
    assertTrue(calendar.isWorkingDay(LocalDate(2026, 11, 6)))
  }

  @Test
  fun easterWeekendShiftsSkipFourDays() {
    assertEquals(LocalDate(2026, 4, 7), calendar.nextWorkingDay(LocalDate(2026, 4, 3)))
    assertEquals(LocalDate(2026, 4, 2), calendar.previousWorkingDay(LocalDate(2026, 4, 6)))
  }

  @Test
  fun shiftLeavesWorkingDaysAlone() {
    val friday = LocalDate(2026, 11, 6)
    assertEquals(friday, calendar.shift(friday, ShiftRule.NEXT_WORKING_DAY))
    assertEquals(LocalDate(2026, 11, 9), calendar.shift(LocalDate(2026, 11, 7), ShiftRule.NEXT_WORKING_DAY))
    assertEquals(LocalDate(2026, 11, 7), calendar.shift(LocalDate(2026, 11, 7), ShiftRule.NONE))
  }
}

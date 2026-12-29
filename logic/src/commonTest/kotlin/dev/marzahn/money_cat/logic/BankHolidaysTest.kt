package dev.marzahn.money_cat.logic

import dev.marzahn.money_cat.logic.calendar.HolidayCalendar
import dev.marzahn.money_cat.logic.calendar.easterSunday
import dev.marzahn.money_cat.logic.calendar.englandAndWales
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDate

class BankHolidaysTest {
  @Test
  fun easterSundayMatchesPublishedDates() {
    val expected = mapOf(
      2024 to LocalDate(2024, 3, 31),
      2025 to LocalDate(2025, 4, 20),
      2026 to LocalDate(2026, 4, 5),
      2027 to LocalDate(2027, 3, 28),
      2028 to LocalDate(2028, 4, 16),
      2029 to LocalDate(2029, 4, 1),
      2030 to LocalDate(2030, 4, 21),
    )
    expected.forEach { (year, date) -> assertEquals(date, easterSunday(year), "Easter $year") }
  }

  @Test
  fun year2026HasTheEightPublishedHolidays() {
    val expected = setOf(
      LocalDate(2026, 1, 1),
      LocalDate(2026, 4, 3),
      LocalDate(2026, 4, 6),
      LocalDate(2026, 5, 4),
      LocalDate(2026, 5, 25),
      LocalDate(2026, 8, 31),
      LocalDate(2026, 12, 25),
      LocalDate(2026, 12, 28),
    )
    assertEquals(expected, englandAndWales(2026).keys)
  }

  @Test
  fun christmasOnSaturdayMovesToMondayAndBoxingDayToTuesday() {
    val days = englandAndWales(2027).keys
    assertTrue(LocalDate(2027, 12, 27) in days)
    assertTrue(LocalDate(2027, 12, 28) in days)
    assertFalse(LocalDate(2027, 12, 25) in days)
  }

  @Test
  fun christmasOnSundayMovesToTuesdayAfterBoxingDay() {
    val days = englandAndWales(2022).keys
    assertTrue(LocalDate(2022, 12, 26) in days)
    assertTrue(LocalDate(2022, 12, 27) in days)
  }

  @Test
  fun newYearOnSaturdayMovesToMonday() {
    assertTrue(LocalDate(2028, 1, 3) in englandAndWales(2028).keys)
  }

  @Test
  fun calendarAnswersAcrossYears() {
    val calendar = HolidayCalendar()
    assertTrue(calendar.isHoliday(LocalDate(2030, 4, 19)))
    assertEquals("Good Friday", calendar.name(LocalDate(2030, 4, 19)))
    assertFalse(calendar.isHoliday(LocalDate(2030, 4, 18)))
  }
}

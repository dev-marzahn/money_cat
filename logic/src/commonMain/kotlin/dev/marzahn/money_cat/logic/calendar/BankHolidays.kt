package dev.marzahn.money_cat.logic.calendar

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import kotlinx.datetime.minus
import kotlinx.datetime.number
import kotlinx.datetime.plus

fun englandAndWales(year: Int): Map<LocalDate, String> {
  val easter = easterSunday(year)
  val fixed = listOf(
    LocalDate(year, 1, 1) to "New Year's Day",
    easter.minus(2, DateTimeUnit.DAY) to "Good Friday",
    easter.plus(1, DateTimeUnit.DAY) to "Easter Monday",
    firstMonday(year, Month.MAY) to "Early May bank holiday",
    lastMonday(year, Month.MAY) to "Spring bank holiday",
    lastMonday(year, Month.AUGUST) to "Summer bank holiday",
    LocalDate(year, 12, 25) to "Christmas Day",
    LocalDate(year, 12, 26) to "Boxing Day",
  )
  val result = fixed.filterNot { it.first.isWeekend() }.toMap().toMutableMap()
  for ((date, name) in fixed.filter { it.first.isWeekend() }.sortedBy { it.first }) {
    var substitute = date
    while (substitute.isWeekend() || substitute in result) substitute = substitute.plus(1, DateTimeUnit.DAY)
    result[substitute] = "$name (substitute day)"
  }
  return result
}

fun easterSunday(year: Int): LocalDate {
  val a = year % 19
  val b = year / 100
  val c = year % 100
  val d = b / 4
  val e = b % 4
  val f = (b + 8) / 25
  val g = (b - f + 1) / 3
  val h = (19 * a + b - d - g + 15) % 30
  val i = c / 4
  val k = c % 4
  val l = (32 + 2 * e + 2 * i - h - k) % 7
  val m = (a + 11 * h + 22 * l) / 451
  val month = (h + l - 7 * m + 114) / 31
  val day = (h + l - 7 * m + 114) % 31 + 1
  return LocalDate(year, month, day)
}

class HolidayCalendar {
  private val years = mutableMapOf<Int, Map<LocalDate, String>>()

  private fun of(year: Int) = years.getOrPut(year) { englandAndWales(year) }

  fun isHoliday(date: LocalDate) = date in of(date.year)

  fun name(date: LocalDate): String? = of(date.year)[date]
}

internal fun LocalDate.isWeekend() = dayOfWeek == DayOfWeek.SATURDAY || dayOfWeek == DayOfWeek.SUNDAY

private fun firstMonday(year: Int, month: Month): LocalDate {
  var date = LocalDate(year, month.number, 1)
  while (date.dayOfWeek != DayOfWeek.MONDAY) date = date.plus(1, DateTimeUnit.DAY)
  return date
}

private fun lastMonday(year: Int, month: Month): LocalDate {
  var date = LocalDate(year, month.number, 1).plus(1, DateTimeUnit.MONTH).minus(1, DateTimeUnit.DAY)
  while (date.dayOfWeek != DayOfWeek.MONDAY) date = date.minus(1, DateTimeUnit.DAY)
  return date
}

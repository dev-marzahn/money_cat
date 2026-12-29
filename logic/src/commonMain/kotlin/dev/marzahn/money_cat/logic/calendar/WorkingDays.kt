package dev.marzahn.money_cat.logic.calendar

import dev.marzahn.money_cat.logic.model.ShiftRule
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus

fun HolidayCalendar.isWorkingDay(date: LocalDate) = !date.isWeekend() && !isHoliday(date)

fun HolidayCalendar.nextWorkingDay(date: LocalDate): LocalDate {
  var day = date
  while (!isWorkingDay(day)) day = day.plus(1, DateTimeUnit.DAY)
  return day
}

fun HolidayCalendar.previousWorkingDay(date: LocalDate): LocalDate {
  var day = date
  while (!isWorkingDay(day)) day = day.minus(1, DateTimeUnit.DAY)
  return day
}

fun HolidayCalendar.shift(date: LocalDate, rule: ShiftRule): LocalDate = when (rule) {
  ShiftRule.NONE -> date
  ShiftRule.NEXT_WORKING_DAY -> nextWorkingDay(date)
  ShiftRule.PREVIOUS_WORKING_DAY -> previousWorkingDay(date)
}

package dev.marzahn.money_cat.logic.model

import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month

enum class IntervalUnit { DAY, WEEK, MONTH, YEAR }

enum class ShiftRule { NONE, NEXT_WORKING_DAY, PREVIOUS_WORKING_DAY }

const val LAST_DAY_OF_MONTH = 0

data class Schedule(
  val intervalCount: Int,
  val intervalUnit: IntervalUnit,
  val anchor: LocalDate,
  val dayOfMonth: Int? = null,
  val excludedMonths: Set<Month> = emptySet(),
  val shift: ShiftRule = ShiftRule.NONE,
  val endDate: LocalDate? = null,
) {
  init {
    require(intervalCount > 0) { "intervalCount must be positive" }
    when (intervalUnit) {
      IntervalUnit.DAY, IntervalUnit.WEEK -> require(dayOfMonth == null) { "dayOfMonth is for month and year units" }
      IntervalUnit.MONTH, IntervalUnit.YEAR -> require(dayOfMonth == null || dayOfMonth in 0..31) { "dayOfMonth 0–31" }
    }
  }

  companion object {
    fun weekly(anchor: LocalDate, shift: ShiftRule = ShiftRule.NONE) = Schedule(1, IntervalUnit.WEEK, anchor, shift = shift)

    fun fourWeekly(anchor: LocalDate, shift: ShiftRule = ShiftRule.NONE) =
      Schedule(4, IntervalUnit.WEEK, anchor, shift = shift)

    fun monthly(anchor: LocalDate, shift: ShiftRule = ShiftRule.NEXT_WORKING_DAY) =
      Schedule(1, IntervalUnit.MONTH, anchor, anchor.day, shift = shift)

    fun monthlyExcluding(anchor: LocalDate, excluded: Set<Month>, shift: ShiftRule = ShiftRule.NEXT_WORKING_DAY) =
      Schedule(1, IntervalUnit.MONTH, anchor, anchor.day, excluded, shift)

    fun quarterly(anchor: LocalDate, shift: ShiftRule = ShiftRule.NEXT_WORKING_DAY) =
      Schedule(3, IntervalUnit.MONTH, anchor, anchor.day, shift = shift)

    fun yearly(anchor: LocalDate, shift: ShiftRule = ShiftRule.NEXT_WORKING_DAY) =
      Schedule(1, IntervalUnit.YEAR, anchor, anchor.day, shift = shift)

    fun lastWorkingDay(anchor: LocalDate) =
      Schedule(1, IntervalUnit.MONTH, anchor, LAST_DAY_OF_MONTH, shift = ShiftRule.PREVIOUS_WORKING_DAY)
  }
}

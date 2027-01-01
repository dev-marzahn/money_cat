package dev.marzahn.money_cat.logic.model

enum class Frequency(val intervalCount: Int, val intervalUnit: IntervalUnit) {
  WEEKLY(1, IntervalUnit.WEEK),
  TWO_WEEKLY(2, IntervalUnit.WEEK),
  FOUR_WEEKLY(4, IntervalUnit.WEEK),
  MONTHLY(1, IntervalUnit.MONTH),
  TWO_MONTHLY(2, IntervalUnit.MONTH),
  QUARTERLY(3, IntervalUnit.MONTH),
  FOUR_MONTHLY(4, IntervalUnit.MONTH),
  HALF_YEARLY(6, IntervalUnit.MONTH),
  YEARLY(1, IntervalUnit.YEAR),
  TWO_YEARLY(2, IntervalUnit.YEAR),
  ;

  companion object {
    fun of(schedule: Schedule): Frequency? =
      entries.firstOrNull { it.intervalCount == schedule.intervalCount && it.intervalUnit == schedule.intervalUnit }
  }
}

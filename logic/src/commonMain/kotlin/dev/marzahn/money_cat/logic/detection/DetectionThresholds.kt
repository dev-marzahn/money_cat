package dev.marzahn.money_cat.logic.detection

object DetectionThresholds {
  const val WEEKLY_DAY_TOLERANCE = 1

  const val MONTHLY_DAY_TOLERANCE = 3

  const val QUARTERLY_DAY_TOLERANCE = 5

  const val YEARLY_DAY_TOLERANCE = 7

  const val PAID_EARLY_DAYS = 10

  const val MIN_PAYMENTS = 2

  const val SUSPECTED_DAY_TOLERANCE = 3

  const val MIN_WEEKLY_PAYMENTS = 4
  const val MIN_FOUR_WEEKLY_PAYMENTS = 3

  const val STOPPED_AFTER_DAYS = 7

  const val OFF_SERIES_RATIO = 3

  const val MIN_MONTHS_FOR_YEARLY_PATTERNS = 13

  const val AMOUNT_VARIANCE_LIMIT = 0.10

  const val MATCH_TOLERANCE_PERCENT = 10L
  const val MATCH_TOLERANCE_MIN_PENCE = 200L

  const val FIRST_INSTALMENT_DIFFERENCE = 0.10
}

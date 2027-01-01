package dev.marzahn.money_cat.logic.detection

import dev.marzahn.money_cat.logic.model.Pence
import kotlin.math.abs

fun currentAmount(payments: List<Pence>): Pence {
  require(payments.isNotEmpty()) { "no payments" }
  val values = payments.map { abs(it.value) }
  val last3 = values.takeLast(3)
  return Pence(if (last3.size < 3 || spread(last3) > DetectionThresholds.AMOUNT_VARIANCE_LIMIT) values.last() else median(last3))
}

internal fun median(values: List<Long>): Long {
  val sorted = values.sorted()
  return sorted[(sorted.size - 1) / 2]
}

internal fun spread(values: List<Long>): Double {
  val median = median(values)
  return if (median == 0L) 0.0 else (values.max() - values.min()).toDouble() / median
}

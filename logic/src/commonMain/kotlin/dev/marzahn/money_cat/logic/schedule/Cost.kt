package dev.marzahn.money_cat.logic.schedule

import dev.marzahn.money_cat.logic.model.Contract
import dev.marzahn.money_cat.logic.model.ContractPart
import dev.marzahn.money_cat.logic.model.IntervalUnit
import dev.marzahn.money_cat.logic.model.Pence

fun paymentsPerYear(part: ContractPart): Pair<Long, Long> {
  val s = part.schedule
  val count = s.intervalCount.toLong()
  return when (s.intervalUnit) {
    IntervalUnit.DAY -> 365L to count
    IntervalUnit.WEEK -> 1461L to 28 * count
    IntervalUnit.MONTH -> (12L - s.excludedMonths.size) to count
    IntervalUnit.YEAR -> 1L to count
  }
}

fun monthlyCost(contract: Contract): Pence = Pence(
  contract.parts.filter { !it.isEnded }.sumOf { part ->
    val (num, den) = paymentsPerYear(part)
    val divisor = den * 12
    (part.currentAmount.value * num + divisor / 2) / divisor
  },
)

package dev.marzahn.money_cat.logic.forecast

import dev.marzahn.money_cat.logic.matching.MatchContext
import dev.marzahn.money_cat.logic.matching.matchPending
import dev.marzahn.money_cat.logic.model.Budget
import dev.marzahn.money_cat.logic.model.CategoryId
import dev.marzahn.money_cat.logic.model.Direction
import dev.marzahn.money_cat.logic.model.Pence
import dev.marzahn.money_cat.logic.model.Txn
import dev.marzahn.money_cat.logic.schedule.monthLength
import dev.marzahn.money_cat.logic.schedule.openOccurrences
import dev.marzahn.money_cat.logic.schedule.paidThrough
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.number
import kotlinx.datetime.plus

const val LOWEST_BALANCE_DAYS = 30

const val LOW_BALANCE_DAYS = LOWEST_BALANCE_DAYS

fun forecast(input: ForecastInput): Forecast {
  val today = input.today
  val end = today.plus(input.horizonDays - 1, DateTimeUnit.DAY)
  val pendingMatches = matchPending(
    input.pending,
    MatchContext(input.contracts, input.overrides, input.linked, input.calendar),
  )
  val pendingByKey = input.pending.associateBy { it.pendingKey }
  val pendingDates = pendingMatches.groupBy({ it.partId }, { pendingByKey.getValue(it.pendingKey).date })

  val dated = mutableListOf<Pair<LocalDate, ForecastRow>>()
  for (contract in input.contracts) {
    val sign = if (contract.direction == Direction.OUT) -1 else 1
    for (part in contract.parts) {
      val linkedDates = input.linked[part.id].orEmpty().map { it.date } + pendingDates[part.id].orEmpty()
      val paid = paidThrough(part, linkedDates, input.overrides, input.calendar)
      for (occurrence in openOccurrences(part, input.overrides, paid, today, end, input.calendar)) {
        val overdue = occurrence.actualDate < today
        dated += (if (overdue) today else occurrence.actualDate) to ForecastRow(
          key = "part:${part.id.value}:${occurrence.nominalDate}",
          kind = if (overdue) RowKind.OVERDUE else RowKind.EXPECTED,
          label = if (contract.parts.size > 1) "${contract.name} · ${part.label}" else contract.name,
          amount = Pence(sign * occurrence.amount.value),
          provenance = Provenance(
            contractId = contract.id,
            partId = part.id,
            nominalDate = occurrence.nominalDate,
            amountOrigin = occurrence.provenance.amountOrigin,
            shiftedFrom = occurrence.provenance.shiftedFrom,
            holidayName = occurrence.provenance.holidayName,
            overridden = occurrence.provenance.overridden,
          ),
        )
      }
    }
  }

  for (plan in input.planned) {
    if (plan.date > end) continue
    val overdue = plan.date < today
    dated += (if (overdue) today else plan.date) to ForecastRow(
      key = "planned:${plan.id.value}",
      kind = if (overdue) RowKind.OVERDUE else RowKind.PLANNED,
      label = plan.name,
      amount = plan.amount,
      provenance = Provenance(plannedId = plan.id, nominalDate = plan.date),
    )
  }

  if (!input.balanceIncludesPending) {
    for (pending in input.pending) {
      dated += today to ForecastRow(
        key = "pending:${pending.pendingKey}",
        kind = RowKind.PENDING,
        label = pending.cleanedText,
        amount = pending.amount,
        provenance = Provenance(partId = pendingMatches.firstOrNull { it.pendingKey == pending.pendingKey }?.partId),
      )
    }
  }

  val matchedKeys = pendingMatches.map { it.pendingKey }.toSet()
  val spending = spendingThisMonth(input, input.pending.filter { it.pendingKey !in matchedKeys })
  val currentMonthLeft = input.budgets.associate { it.id to budgetLeft(it, spending[it.categoryId]) }
  dated += budgetRows(input, end, spending)

  val byDate = dated.groupBy({ it.first }, { it.second })
  var balance = input.startBalance
  val days = (0 until input.horizonDays).map { offset ->
    val date = today.plus(offset, DateTimeUnit.DAY)
    val rows = byDate[date].orEmpty().sortedWith(rowOrder)
    rows.forEach { balance += it.amount }
    ForecastDay(date, rows, balance, belowThreshold = balance < input.lowBalanceThreshold)
  }
  return Forecast(
    days,
    summary(input, days, currentMonthLeft.values.fold(Pence.ZERO, Pence::plus)),
    lowBalanceWarning(days, input.lowBalanceThreshold),
  )
}

private fun lowBalanceWarning(days: List<ForecastDay>, threshold: Pence): LowBalanceWarning? {
  val window = days.take(LOW_BALANCE_DAYS)
  val start = window.indexOfFirst { it.belowThreshold }
  if (start < 0) return null
  val run = window.drop(start).takeWhile { it.belowThreshold }
  val lowest = run.minBy { it.endBalance.value }
  return LowBalanceWarning(threshold, run.first().date, lowest.endBalance, lowest.date)
}

private val rowOrder = compareBy<ForecastRow>({ if (it.amount.value > 0) 0 else 1 }, { it.label }, { it.key })

private fun spendingThisMonth(input: ForecastInput, unmatchedPending: List<Txn.Pending>): Map<CategoryId, Pence> {
  val result = input.bookedSpending.toMutableMap()
  for (pending in unmatchedPending) {
    val category = input.pendingCategories[pending.pendingKey] ?: continue
    if (pending.date.year != input.today.year || pending.date.month != input.today.month) continue
    result[category] = (result[category] ?: Pence.ZERO) - pending.amount
  }
  return result
}

private fun budgetLeft(budget: Budget, spent: Pence?): Pence =
  maxOf(budget.monthlyAmount - maxOf(spent ?: Pence.ZERO, Pence.ZERO), Pence.ZERO)

private fun budgetRows(
  input: ForecastInput,
  end: LocalDate,
  spending: Map<CategoryId, Pence>,
): List<Pair<LocalDate, ForecastRow>> {
  val rows = mutableListOf<Pair<LocalDate, ForecastRow>>()
  var year = input.today.year
  var month = input.today.month.number
  while (true) {
    val monthEnd = LocalDate(year, month, monthLength(year, month))
    if (monthEnd > end) break
    val isCurrent = year == input.today.year && month == input.today.month.number
    for (budget in input.budgets) {
      val spent = if (isCurrent) maxOf(spending[budget.categoryId] ?: Pence.ZERO, Pence.ZERO) else null
      val left = if (isCurrent) budgetLeft(budget, spent) else budget.monthlyAmount
      val name = input.categoryNames[budget.categoryId] ?: "Budget"
      rows += monthEnd to ForecastRow(
        key = "budget:${budget.id.value}:$year-${month.toString().padStart(2, '0')}",
        kind = RowKind.BUDGET,
        label = "Budget: $name",
        amount = -left,
        provenance = Provenance(budgetId = budget.id, spent = spent),
      )
    }
    if (month == 12) {
      year++
      month = 1
    } else {
      month++
    }
  }
  return rows
}

private fun summary(input: ForecastInput, days: List<ForecastDay>, budgetLeftThisMonth: Pence): PaydaySummary {
  val salaryId = input.contracts.firstOrNull { it.isSalary }?.id
  var nextSalary: LocalDate? = null
  var moneyLeft: Pence? = null
  if (salaryId != null) {
    var before = input.startBalance
    search@ for (day in days) {
      for (row in day.rows) {
        if (row.provenance.contractId == salaryId) {
          nextSalary = day.date
          moneyLeft = before
          break@search
        }
        before += row.amount
      }
    }
  }
  val today = input.today
  if (nextSalary != null && moneyLeft != null) {
    val monthEnd = LocalDate(today.year, today.month.number, monthLength(today.year, today.month.number))
    if (nextSalary <= monthEnd) moneyLeft -= budgetLeftThisMonth
  }
  val lowest = days.take(LOWEST_BALANCE_DAYS).minBy { it.endBalance.value }
  return PaydaySummary(
    nextSalary = nextSalary,
    daysLeft = nextSalary?.let { today.daysUntil(it) },
    moneyLeft = moneyLeft,
    lowestBalance = lowest.endBalance,
    lowestBalanceDate = lowest.date,
  )
}

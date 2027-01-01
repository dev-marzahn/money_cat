package dev.marzahn.money_cat.logic.detection

import dev.marzahn.money_cat.logic.calendar.HolidayCalendar
import dev.marzahn.money_cat.logic.calendar.isWorkingDay
import dev.marzahn.money_cat.logic.calendar.shift
import dev.marzahn.money_cat.logic.model.AmountChange
import dev.marzahn.money_cat.logic.model.AmountOrigin
import dev.marzahn.money_cat.logic.model.Contract
import dev.marzahn.money_cat.logic.model.ContractId
import dev.marzahn.money_cat.logic.model.ContractPart
import dev.marzahn.money_cat.logic.model.Direction
import dev.marzahn.money_cat.logic.model.IntervalUnit
import dev.marzahn.money_cat.logic.model.LAST_DAY_OF_MONTH
import dev.marzahn.money_cat.logic.model.PartId
import dev.marzahn.money_cat.logic.model.Pence
import dev.marzahn.money_cat.logic.model.Schedule
import dev.marzahn.money_cat.logic.model.ShiftRule
import dev.marzahn.money_cat.logic.model.TransactionId
import dev.marzahn.money_cat.logic.matching.withinTolerance
import dev.marzahn.money_cat.logic.model.Txn
import dev.marzahn.money_cat.logic.schedule.monthIndex
import dev.marzahn.money_cat.logic.schedule.monthLength
import kotlin.math.abs
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import kotlinx.datetime.daysUntil
import kotlinx.datetime.minus
import kotlinx.datetime.number
import kotlinx.datetime.plus

data class Fingerprint(
  val cleanedText: String,
  val direction: Direction,
  val intervalCount: Int,
  val intervalUnit: IntervalUnit,
)

data class BasisTransaction(val transactionId: TransactionId, val partIndex: Int)

data class Suggestion(val fingerprint: Fingerprint, val contract: Contract, val basis: List<BasisTransaction>)

fun detect(
  unlinked: List<Txn.Booked>,
  dismissed: Set<Fingerprint>,
  calendar: HolidayCalendar,
  today: LocalDate? = null,
): List<Suggestion> {
  val groups = unlinked.filter { it.cleanedText.isNotBlank() && it.amount.value != 0L }
    .groupBy { it.cleanedText to it.direction }
    .values
    .map { it.sortedWith(CHRONOLOGICAL) }
  return (if (today != null) joinRenamed(groups, today) else groups)
    .mapNotNull { group -> detectGroup(group, calendar, today) }
    .filter { it.fingerprint !in dismissed }
    .sortedBy { it.fingerprint.cleanedText }
}

private val CHRONOLOGICAL = compareBy<Txn.Booked>({ it.date }, { it.id.value })

private fun joinRenamed(groups: List<List<Txn.Booked>>, today: LocalDate): List<List<Txn.Booked>> {
  val result = groups.toMutableList()
  for (old in groups) {
    if (old !in result) continue
    val (interval, chain) = bestChain(old, excludedMonths(old.map { it.date })) ?: continue
    val last = chain.payments.last()
    val due = nextDue(last.date, interval, chain.skipped)
    if (!stopped(last.date, interval, chain.skipped, today)) continue
    val early = interval.tolerance + if (paysEarly(last.direction, interval)) DetectionThresholds.PAID_EARLY_DAYS else 0
    val successor = result.filter { group ->
      val start = group.first()
      group !== old && start.direction == last.direction && start.date > last.date &&
        start.date >= due.minus(early, DateTimeUnit.DAY) && start.date <= due.plus(interval.tolerance, DateTimeUnit.DAY) &&
        withinTolerance(start.amount, Pence(abs(last.amount.value)))
    }.singleOrNull() ?: continue
    result.remove(old)
    result.remove(successor)
    result.add((old + successor).sortedWith(CHRONOLOGICAL))
  }
  return result
}

private fun paysEarly(direction: Direction, interval: Interval) = direction == Direction.IN && interval.unit != IntervalUnit.WEEK

private enum class Interval(val count: Int, val unit: IntervalUnit, val tolerance: Int, val minPayments: Int) {
  WEEKLY(1, IntervalUnit.WEEK, DetectionThresholds.WEEKLY_DAY_TOLERANCE, DetectionThresholds.MIN_WEEKLY_PAYMENTS),
  FOUR_WEEKLY(4, IntervalUnit.WEEK, DetectionThresholds.WEEKLY_DAY_TOLERANCE, DetectionThresholds.MIN_FOUR_WEEKLY_PAYMENTS),
  MONTHLY(1, IntervalUnit.MONTH, DetectionThresholds.MONTHLY_DAY_TOLERANCE, DetectionThresholds.MIN_PAYMENTS),
  QUARTERLY(3, IntervalUnit.MONTH, DetectionThresholds.QUARTERLY_DAY_TOLERANCE, DetectionThresholds.MIN_PAYMENTS),
  YEARLY(1, IntervalUnit.YEAR, DetectionThresholds.YEARLY_DAY_TOLERANCE, DetectionThresholds.MIN_PAYMENTS),
}

private fun detectGroup(group: List<Txn.Booked>, calendar: HolidayCalendar, today: LocalDate?): Suggestion? {
  if (group.size < DetectionThresholds.MIN_PAYMENTS) return null
  val (interval, chain) = bestChain(group, excludedMonths(group.map { it.date })) ?: return null
  val samples = chain.payments
  val excluded = chain.skipped
  if (today != null && stopped(samples.last().date, interval, excluded, today)) return null
  val first = samples.last()
  val fingerprint = Fingerprint(first.cleanedText, first.direction, interval.count, interval.unit)

  val split = if (interval == Interval.MONTHLY) splitFirstInstalments(samples, excluded) else null
  val plans = if (split != null) {
    val (firstMonth, instalments, rest) = split
    listOf(
      PartPlan("First instalment", instalments, Interval.YEARLY, emptySet()),
      PartPlan("Instalments", rest, Interval.MONTHLY, excluded + firstMonth),
    )
  } else {
    listOf(PartPlan(first.cleanedText, samples, interval, excluded))
  }
  val contractParts = plans.mapIndexed { index, plan -> part(index, plan, calendar) }
  val basis = plans.flatMapIndexed { index, plan -> plan.samples.map { BasisTransaction(it.id, index) } }
  return Suggestion(
    fingerprint,
    Contract(ContractId(0), first.cleanedText, null, first.direction, isSalary = false, parts = contractParts),
    basis,
  )
}

private fun bestChain(group: List<Txn.Booked>, excluded: Set<Month>): Pair<Interval, Chain>? {
  val chains = Interval.entries.mapNotNull { interval -> chainFor(group, interval, excluded)?.let { interval to it } }
  val longest = chains.maxOfOrNull { it.second.payments.size } ?: return null
  val best = chains.filter { it.second.payments.size == longest }
  val fourWeekly = best.firstOrNull { it.first == Interval.FOUR_WEEKLY }
  val monthly = best.firstOrNull { it.first == Interval.MONTHLY }
  if (fourWeekly != null && monthly != null) {
    return if (fourWeekly.second.payments.map { it.date.day }.distinct().size > 1) fourWeekly else monthly
  }
  return best.first()
}

private data class Chain(val payments: List<Txn.Booked>, val skipped: Set<Month>)

private fun chainFor(group: List<Txn.Booked>, interval: Interval, excluded: Set<Month>): Chain? {
  val monthEnd = interval.unit == IntervalUnit.MONTH && daysToMonthEnd(group.last().date) <= interval.tolerance
  val chain = listOfNotNull(
    walkBack(group, interval, excluded, fromMonthEnd = false),
    if (monthEnd) walkBack(group, interval, excluded, fromMonthEnd = true) else null,
  ).maxBy { it.payments.size }
  val payments = chain.payments
  if (payments.size < interval.minPayments) return null
  if (payments.size == 2) {
    val expected = stepBack(payments.last().date, interval, 1, fromMonthEnd = false)
    if (abs(payments.first().date.daysUntil(expected)) > DetectionThresholds.SUSPECTED_DAY_TOLERANCE) return null
  }
  val offSeries = group.count { it.date >= payments.first().date && it !in payments }
  return if (offSeries * DetectionThresholds.OFF_SERIES_RATIO <= payments.size) chain else null
}

private fun walkBack(group: List<Txn.Booked>, interval: Interval, excluded: Set<Month>, fromMonthEnd: Boolean): Chain {
  val latest = group.last()
  val early = interval.tolerance + if (paysEarly(latest.direction, interval)) DetectionThresholds.PAID_EARLY_DAYS else 0
  val canSkip = interval == Interval.MONTHLY
  val chain = mutableListOf(latest)
  val skipped = mutableSetOf<Month>()
  val pendingSkips = mutableSetOf<Month>()
  val remaining = group.dropLast(1).toMutableList()
  var k = 1
  while (true) {
    val expected = stepBack(latest.date, interval, k, fromMonthEnd)
    if (expected.plus(interval.tolerance, DateTimeUnit.DAY) < group.first().date) break
    k++
    val match = remaining
      .filter { it.date >= expected.minus(early, DateTimeUnit.DAY) && it.date <= expected.plus(interval.tolerance, DateTimeUnit.DAY) }
      .minWithOrNull(compareBy({ abs(abs(it.amount.value) - abs(latest.amount.value)) }, { abs(it.date.daysUntil(expected)) }))
    if (match == null) {
      if (canSkip && expected.month in excluded) {
        pendingSkips += expected.month
        continue
      }
      break
    }
    chain += match
    remaining -= match
    skipped += pendingSkips
    pendingSkips.clear()
  }
  return Chain(chain.reversed(), skipped)
}

private fun stepBack(date: LocalDate, interval: Interval, k: Int, fromMonthEnd: Boolean): LocalDate = when (interval.unit) {
  IntervalUnit.DAY -> date.minus(k * interval.count, DateTimeUnit.DAY)
  IntervalUnit.WEEK -> date.minus(k * interval.count * 7, DateTimeUnit.DAY)
  IntervalUnit.MONTH, IntervalUnit.YEAR -> {
    val months = k * interval.count * if (interval.unit == IntervalUnit.YEAR) 12 else 1
    val month = LocalDate(date.year, date.month.number, 1).minus(months, DateTimeUnit.MONTH)
    val length = monthLength(month.year, month.month.number)
    val day = if (fromMonthEnd) length - daysToMonthEnd(date) else minOf(date.day, length)
    LocalDate(month.year, month.month.number, day.coerceIn(1, length))
  }
}

private fun stopped(latest: LocalDate, interval: Interval, excluded: Set<Month>, today: LocalDate): Boolean =
  nextDue(latest, interval, excluded).plus(interval.tolerance + DetectionThresholds.STOPPED_AFTER_DAYS, DateTimeUnit.DAY) < today

private fun nextDue(latest: LocalDate, interval: Interval, excluded: Set<Month>): LocalDate {
  var next = stepBack(latest, interval, -1, fromMonthEnd = false)
  var steps = 0
  while (interval == Interval.MONTHLY && next.month in excluded && steps++ < 12) {
    next = next.plus(1, DateTimeUnit.MONTH)
  }
  return next
}

private fun daysToMonthEnd(date: LocalDate) = monthLength(date.year, date.month.number) - date.day

private fun excludedMonths(dates: List<LocalDate>): Set<Month> {
  val firstIndex = monthIndex(dates.first())
  val lastIndex = monthIndex(dates.last())
  if (lastIndex - firstIndex + 1 < DetectionThresholds.MIN_MONTHS_FOR_YEARLY_PATTERNS) return emptySet()
  val paid = dates.map { monthIndex(it) }.toSet()
  val unpaid = (firstIndex..lastIndex).filter { it !in paid }
  val unpaidMonths = unpaid.map { Month.entries[it.mod(12)] }.toSet()
  val excluded = unpaidMonths.filter { month ->
    (firstIndex..lastIndex).filter { Month.entries[it.mod(12)] == month }.none { it in paid }
  }.toSet()
  return if (excluded.size in 1..6) excluded else emptySet()
}

private fun splitFirstInstalments(
  samples: List<Txn.Booked>,
  excluded: Set<Month>,
): Triple<Month, List<Txn.Booked>, List<Txn.Booked>>? {
  if (excluded.isEmpty()) return null
  val cycleStarts = samples.zipWithNext().filter { (a, b) -> monthIndex(b.date) - monthIndex(a.date) > 1 }.map { it.second }
  val month = cycleStarts.map { it.date.month }.distinct().singleOrNull() ?: return null
  val (instalments, rest) = samples.partition { it.date.month == month }
  if (rest.size < DetectionThresholds.MIN_PAYMENTS) return null
  val restAmounts = rest.map { abs(it.amount.value) }
  val restMedian = median(restAmounts)
  if (spread(restAmounts) > DetectionThresholds.AMOUNT_VARIANCE_LIMIT) return null
  val allDiffer = instalments.all {
    abs(abs(it.amount.value) - restMedian).toDouble() / restMedian > DetectionThresholds.FIRST_INSTALMENT_DIFFERENCE
  }
  return if (allDiffer) Triple(month, instalments, rest) else null
}

private data class PartPlan(
  val label: String,
  val samples: List<Txn.Booked>,
  val interval: Interval,
  val excluded: Set<Month>,
)

private fun part(index: Int, plan: PartPlan, calendar: HolidayCalendar): ContractPart {
  val (label, samples, interval, excluded) = plan
  val direction = samples.first().direction
  val anySampleOnNonWorkingDay = samples.any { !calendar.isWorkingDay(it.date) }
  val defaultShift = if (direction == Direction.OUT) ShiftRule.NEXT_WORKING_DAY else ShiftRule.PREVIOUS_WORKING_DAY
  val schedule: Schedule
  val nominals: List<LocalDate>
  when (interval.unit) {
    IntervalUnit.DAY, IntervalUnit.WEEK -> {
      val shift = if (anySampleOnNonWorkingDay) ShiftRule.NONE else defaultShift
      nominals = samples.map { it.date }
      schedule = Schedule(interval.count, interval.unit, nominals.last(), null, emptySet(), shift)
    }
    IntervalUnit.MONTH, IntervalUnit.YEAR -> {
      val fit = bestDayAndShift(samples.map { it.date }, anySampleOnNonWorkingDay, defaultShift, calendar)
      nominals = samples.map { nominalFor(it.date, fit.day, fit.shift, calendar) }
      schedule = Schedule(interval.count, interval.unit, nominals.last(), fit.day, excluded, fit.shift)
    }
  }
  return ContractPart(PartId(index.toLong()), label, schedule, samples.first().date, amounts(samples, nominals))
}

private data class DayFit(val day: Int, val shift: ShiftRule, val explained: Int)

private fun bestDayAndShift(
  dates: List<LocalDate>,
  anyOnNonWorkingDay: Boolean,
  defaultShift: ShiftRule,
  calendar: HolidayCalendar,
): DayFit {
  val shifts = if (anyOnNonWorkingDay) listOf(ShiftRule.NONE) else ShiftRule.entries
  val dayCounts = dates.groupingBy { it.day }.eachCount()
  val days = (dates.flatMap { d -> (0..DetectionThresholds.MONTHLY_DAY_TOLERANCE).map { d.day - it } }.filter { it >= 1 } +
    LAST_DAY_OF_MONTH).distinct()
  val fits = days.flatMap { day ->
    shifts.map { shift ->
      DayFit(day, shift, dates.count { date -> candidateNominals(date, day).any { calendar.shift(it, shift) == date } })
    }
  }
  return fits.maxWith(
    compareBy<DayFit>(
      { it.explained },
      { it.shift == defaultShift || anyOnNonWorkingDay },
      { it.day == LAST_DAY_OF_MONTH },
      { if (it.day == LAST_DAY_OF_MONTH) 0 else dayCounts[it.day] ?: 0 },
      { -it.day },
    ),
  )
}

private fun candidateNominals(date: LocalDate, day: Int): List<LocalDate> = (-1..1).map { offset ->
  val month = LocalDate(date.year, date.month.number, 1).plus(offset, DateTimeUnit.MONTH)
  val length = monthLength(month.year, month.month.number)
  LocalDate(month.year, month.month.number, if (day == LAST_DAY_OF_MONTH) length else minOf(day, length))
}

private fun nominalFor(date: LocalDate, day: Int, shift: ShiftRule, calendar: HolidayCalendar): LocalDate {
  val candidates = candidateNominals(date, day)
  return candidates.firstOrNull { calendar.shift(it, shift) == date } ?: candidates.minBy { abs(it.daysUntil(date)) }
}

private fun amounts(samples: List<Txn.Booked>, nominals: List<LocalDate>): List<AmountChange> {
  val values = samples.map { abs(it.amount.value) }
  val current = currentAmount(values.map(::Pence)).value
  val start = nominals.first()
  if (values.size >= 3 && values[values.size - 1] == values[values.size - 2] && values[values.size - 3] != values.last()) {
    val before = values.dropLast(2)
    return listOf(
      AmountChange(start, Pence(before.last()), AmountOrigin.DETECTED),
      AmountChange(nominals[nominals.size - 2], Pence(values.last()), AmountOrigin.DETECTED),
    )
  }
  return listOf(AmountChange(start, Pence(current), AmountOrigin.DETECTED))
}

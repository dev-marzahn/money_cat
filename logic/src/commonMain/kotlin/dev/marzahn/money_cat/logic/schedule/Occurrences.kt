package dev.marzahn.money_cat.logic.schedule

import dev.marzahn.money_cat.logic.calendar.HolidayCalendar
import dev.marzahn.money_cat.logic.calendar.shift
import dev.marzahn.money_cat.logic.model.AmountOrigin
import dev.marzahn.money_cat.logic.model.ContractPart
import dev.marzahn.money_cat.logic.model.IntervalUnit
import dev.marzahn.money_cat.logic.model.LAST_DAY_OF_MONTH
import dev.marzahn.money_cat.logic.model.OccurrenceOverride
import dev.marzahn.money_cat.logic.model.Pence
import dev.marzahn.money_cat.logic.model.Schedule
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.minus
import kotlinx.datetime.number
import kotlinx.datetime.plus

data class Occurrence(
  val nominalDate: LocalDate,
  val actualDate: LocalDate,
  val amount: Pence,
  val provenance: OccurrenceProvenance,
)

data class OccurrenceProvenance(
  val amountOrigin: AmountOrigin,
  val shiftedFrom: LocalDate?,
  val holidayName: String?,
  val overridden: Boolean,
)

private const val SHIFT_MARGIN_DAYS = 10

fun occurrences(
  part: ContractPart,
  overrides: List<OccurrenceOverride>,
  from: LocalDate,
  to: LocalDate,
  calendar: HolidayCalendar,
): List<Occurrence> = occurrencesIgnoringStart(part, overrides, from, to, calendar)
  .filter { it.nominalDate >= part.startDate }

internal fun occurrencesIgnoringStart(
  part: ContractPart,
  overrides: List<OccurrenceOverride>,
  from: LocalDate,
  to: LocalDate,
  calendar: HolidayCalendar,
): List<Occurrence> {
  val schedule = part.schedule
  val byNominal = overrides.filter { it.partId == part.id }.associateBy { it.nominalDate }
  val window = nominalDates(
    schedule,
    from.minus(SHIFT_MARGIN_DAYS, DateTimeUnit.DAY),
    to.plus(SHIFT_MARGIN_DAYS, DateTimeUnit.DAY),
  )
  val overridden = byNominal.keys.filter { isNominalDate(schedule, it) }
  return (window + overridden).distinct().sorted()
    .mapNotNull { nominal ->
      val override = byNominal[nominal]
      if (override?.skipped == true) return@mapNotNull null
      val shifted = calendar.shift(nominal, schedule.shift)
      val change = part.amountChangeOn(nominal)
      Occurrence(
        nominalDate = nominal,
        actualDate = override?.newDate ?: shifted,
        amount = override?.newAmount ?: change.amount,
        provenance = OccurrenceProvenance(
          amountOrigin = change.origin,
          shiftedFrom = nominal.takeIf { shifted != nominal && override?.newDate == null },
          holidayName = calendar.name(nominal).takeIf { shifted != nominal && override?.newDate == null },
          overridden = override != null,
        ),
      )
    }
    .filter { it.actualDate in from..to }
}

fun nominalDates(schedule: Schedule, from: LocalDate, to: LocalDate): List<LocalDate> {
  if (from > to) return emptyList()
  val (kMin, kMax) = stepRange(schedule, from, to)
  return (kMin..kMax).map { nominalDate(schedule, it) }
    .filter { it in from..to }
    .filter { it.month !in schedule.excludedMonths }
    .filter { schedule.endDate == null || it <= schedule.endDate }
}

fun isNominalDate(schedule: Schedule, date: LocalDate) = date in nominalDates(schedule, date, date)

private fun stepRange(schedule: Schedule, from: LocalDate, to: LocalDate): Pair<Int, Int> = when (schedule.intervalUnit) {
  IntervalUnit.DAY, IntervalUnit.WEEK -> {
    val step = stepDays(schedule)
    schedule.anchor.daysUntil(from).floorDiv(step) - 1 to schedule.anchor.daysUntil(to).floorDiv(step) + 1
  }
  IntervalUnit.MONTH, IntervalUnit.YEAR -> {
    val step = stepMonths(schedule)
    val anchorIndex = monthIndex(schedule.anchor)
    (monthIndex(from) - anchorIndex).floorDiv(step) - 1 to (monthIndex(to) - anchorIndex).floorDiv(step) + 1
  }
}

private fun nominalDate(schedule: Schedule, k: Int): LocalDate = when (schedule.intervalUnit) {
  IntervalUnit.DAY, IntervalUnit.WEEK -> schedule.anchor.plus(k * stepDays(schedule), DateTimeUnit.DAY)
  IntervalUnit.MONTH, IntervalUnit.YEAR -> {
    val index = monthIndex(schedule.anchor) + k * stepMonths(schedule)
    val year = index.floorDiv(12)
    val month = index.mod(12) + 1
    val length = monthLength(year, month)
    val wanted = schedule.dayOfMonth ?: schedule.anchor.day
    LocalDate(year, month, if (wanted == LAST_DAY_OF_MONTH) length else minOf(wanted, length))
  }
}

private fun stepDays(schedule: Schedule) =
  schedule.intervalCount * if (schedule.intervalUnit == IntervalUnit.WEEK) 7 else 1

private fun stepMonths(schedule: Schedule) =
  schedule.intervalCount * if (schedule.intervalUnit == IntervalUnit.YEAR) 12 else 1

internal fun monthIndex(date: LocalDate) = date.year * 12 + date.month.number - 1

internal fun monthLength(year: Int, month: Int): Int =
  LocalDate(year, month, 1).plus(1, DateTimeUnit.MONTH).minus(1, DateTimeUnit.DAY).day

const val EARLY_PAYMENT_DAYS = 3

private const val COVER_LOOKBACK_DAYS = 400

fun paidThrough(
  part: ContractPart,
  linkedDates: List<LocalDate>,
  overrides: List<OccurrenceOverride>,
  calendar: HolidayCalendar,
): LocalDate? = linkedDates.mapNotNull { date ->
  val cover = date.plus(EARLY_PAYMENT_DAYS, DateTimeUnit.DAY)
  occurrencesIgnoringStart(part, overrides, cover.minus(COVER_LOOKBACK_DAYS, DateTimeUnit.DAY), cover, calendar)
    .maxOfOrNull { it.nominalDate }
}.maxOrNull()

fun openOccurrences(
  part: ContractPart,
  overrides: List<OccurrenceOverride>,
  paidThrough: LocalDate?,
  today: LocalDate,
  to: LocalDate,
  calendar: HolidayCalendar,
): List<Occurrence> {
  val from = minOf(paidThrough ?: part.startDate, part.startDate).minus(SHIFT_MARGIN_DAYS, DateTimeUnit.DAY)
  return occurrences(part, overrides, from, to, calendar)
    .filter { paidThrough == null || it.nominalDate > paidThrough }
    .filter { !part.isEnded || it.actualDate >= today }
}

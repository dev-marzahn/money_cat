package dev.marzahn.money_cat.feature.forecast

import androidx.compose.runtime.Composable
import dev.marzahn.money_cat.R
import dev.marzahn.money_cat.logic.forecast.ForecastRow
import dev.marzahn.money_cat.logic.forecast.RowKind
import dev.marzahn.money_cat.logic.model.Pence
import dev.marzahn.money_cat.ui.components.Amount
import dev.marzahn.money_cat.ui.components.AmountTone
import dev.marzahn.money_cat.ui.components.CompactRow
import dev.marzahn.money_cat.ui.components.CardSlice
import dev.marzahn.money_cat.ui.components.IconBadge
import dev.marzahn.money_cat.ui.components.Monogram
import dev.marzahn.money_cat.ui.components.RowEmphasis
import dev.marzahn.money_cat.ui.components.StatusChip
import dev.marzahn.money_cat.ui.components.Tone
import dev.marzahn.money_cat.ui.format.formatDay
import dev.marzahn.money_cat.ui.format.formatMoney

private const val PART_SEPARATOR = " · "

@Composable
fun ForecastRowItem(row: ForecastRow, slice: CardSlice, onClick: () -> Unit) {
  val p = row.provenance
  when (row.kind) {
    RowKind.BUDGET -> {
      val left = Pence(-row.amount.value)
      val spent = p.spent ?: Pence.ZERO
      CompactRow(
        headline = "${row.label.removePrefix("Budget: ")} budget",
        supporting = "${formatMoney(left)} left of ${formatMoney(Pence(spent.value + left.value))}",
        leading = { IconBadge(R.drawable.ic_pie_chart, tone = Tone.Secondary) },
        trailing = { Amount(row.amount, tone = AmountTone.Muted) },
        slice = slice,
        onClick = onClick,
      )
    }
    RowKind.OVERDUE -> CompactRow(
      headline = row.label.substringBeforeLast(PART_SEPARATOR),
      supporting = p.nominalDate?.let { "${if (p.plannedId != null) "Planned for" else "Due"} ${formatDay(it)}, not paid yet" },
      leading = { IconBadge(R.drawable.ic_warning, tone = Tone.Warning) },
      trailing = { Amount(row.amount, tone = AmountTone.Neutral) },
      emphasis = RowEmphasis.Warning,
      slice = slice,
      onClick = onClick,
    )
    RowKind.PLANNED -> CompactRow(
      headline = row.label,
      tags = { StatusChip("Planned", icon = R.drawable.ic_event) },
      leading = { Monogram(row.label, tone = if (row.amount.value > 0) Tone.Income else Tone.Secondary) },
      trailing = { Amount(row.amount) },
      slice = slice,
      onClick = onClick,
    )
    RowKind.PENDING -> CompactRow(
      headline = row.label,
      tags = { StatusChip("Pending", tone = Tone.Pending, icon = R.drawable.ic_schedule) },
      leading = { Monogram(row.label, tone = Tone.Pending) },
      trailing = { Amount(row.amount) },
      slice = slice,
      onClick = onClick,
    )
    RowKind.EXPECTED -> CompactRow(
      headline = row.label.substringBeforeLast(PART_SEPARATOR),
      supporting = listOfNotNull(
        row.label.substringAfterLast(PART_SEPARATOR, missingDelimiterValue = "").ifEmpty { null },
        p.holidayName?.let { "Moved for $it" } ?: p.shiftedFrom?.let { "Moved from ${formatDay(it)}" },
      ).joinToString(" · ").ifEmpty { null },
      tags = if (p.overridden) {
        { StatusChip("Edited", icon = R.drawable.ic_edit) }
      } else {
        null
      },
      leading = { Monogram(row.label, tone = if (row.amount.value > 0) Tone.Income else Tone.Secondary) },
      trailing = { Amount(row.amount) },
      slice = slice,
      onClick = onClick,
    )
  }
}

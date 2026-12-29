package dev.marzahn.money_cat.feature.forecast

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import dev.marzahn.money_cat.R
import dev.marzahn.money_cat.data.db.LinkedTransactionRow
import dev.marzahn.money_cat.logic.forecast.ForecastRow
import dev.marzahn.money_cat.logic.forecast.RowKind
import dev.marzahn.money_cat.logic.model.AmountOrigin
import dev.marzahn.money_cat.logic.model.Pence
import dev.marzahn.money_cat.ui.components.ActionCard
import dev.marzahn.money_cat.ui.components.SheetAction
import dev.marzahn.money_cat.ui.components.Amount
import androidx.compose.foundation.layout.Column
import dev.marzahn.money_cat.ui.components.CardSlice
import dev.marzahn.money_cat.ui.components.IconBadge
import dev.marzahn.money_cat.ui.components.CompactRow
import dev.marzahn.money_cat.ui.components.MoneySheet
import dev.marzahn.money_cat.ui.components.Monogram
import dev.marzahn.money_cat.ui.components.SheetHeader
import dev.marzahn.money_cat.ui.components.SheetSection
import dev.marzahn.money_cat.ui.components.StatusChip
import dev.marzahn.money_cat.ui.components.Tone
import dev.marzahn.money_cat.ui.format.formatDay
import dev.marzahn.money_cat.ui.format.formatMoney
import dev.marzahn.money_cat.ui.theme.MoneyCat
import kotlinx.datetime.LocalDate

@Composable
fun WhySheet(
  row: ForecastRow,
  date: LocalDate?,
  loadHistory: suspend () -> List<LinkedTransactionRow>,
  onDismiss: () -> Unit,
  onEditPayment: () -> Unit,
  onSkip: () -> Unit,
  onOpenContract: () -> Unit,
  onLink: () -> Unit,
) {
  var history by remember { mutableStateOf<List<LinkedTransactionRow>>(emptyList()) }
  LaunchedEffect(row.key) { if (row.provenance.partId != null) history = loadHistory() }
  val p = row.provenance
  MoneySheet(onDismiss) {
    SheetHeader(
      title = if (row.kind == RowKind.BUDGET) "${row.label.removePrefix("Budget: ")} budget" else row.label,
      supporting = when (row.kind) {
        RowKind.OVERDUE -> p.nominalDate?.let { "Was due ${formatDay(it)}" }
        RowKind.PENDING -> "Waiting for the bank to book it"
        RowKind.BUDGET -> "Spread over the rest of the month"
        RowKind.EXPECTED, RowKind.PLANNED -> date?.let { "Expected ${formatDay(it)}" }
      },
      leading = {
        when (row.kind) {
          RowKind.BUDGET -> IconBadge(R.drawable.ic_pie_chart, tone = Tone.Secondary, size = MoneyCat.sizes.avatarLarge)
          RowKind.OVERDUE -> IconBadge(R.drawable.ic_warning, tone = Tone.Warning, size = MoneyCat.sizes.avatarLarge)
          RowKind.PENDING -> Monogram(row.label, tone = Tone.Pending, size = MoneyCat.sizes.avatarLarge)
          RowKind.EXPECTED, RowKind.PLANNED ->
            Monogram(row.label, tone = if (row.amount.value > 0) Tone.Income else Tone.Secondary, size = MoneyCat.sizes.avatarLarge)
        }
      },
      amount = { Amount(row.amount, style = MoneyCat.amounts.large) },
      chips = {
        when (row.kind) {
          RowKind.OVERDUE -> StatusChip("Overdue", tone = Tone.Warning, icon = R.drawable.ic_warning)
          RowKind.PENDING -> StatusChip("Pending", tone = Tone.Pending, icon = R.drawable.ic_schedule)
          RowKind.BUDGET -> StatusChip("Budget", tone = Tone.Secondary, icon = R.drawable.ic_pie_chart)
          RowKind.EXPECTED -> StatusChip("Forecast", tone = Tone.Primary, icon = R.drawable.ic_autorenew)
          RowKind.PLANNED -> StatusChip("Planned", icon = R.drawable.ic_event)
        }
        if (p.overridden) StatusChip("Edited", icon = R.drawable.ic_edit)
      },
    )
    if (p.partId != null && row.kind != RowKind.PENDING) {
      ActionCard(
        listOf(
          SheetAction("Edit forecast", R.drawable.ic_edit, onEditPayment),
          SheetAction("Open contract", R.drawable.ic_autorenew, onOpenContract),
          SheetAction("Link a transaction", R.drawable.ic_link, onLink),
          SheetAction("Delete", R.drawable.ic_delete, onSkip, destructive = true),
        ),
        Modifier.padding(top = MoneyCat.spacing.xs),
      )
    }

    val reasons = buildList {
      when (row.kind) {
        RowKind.EXPECTED, RowKind.OVERDUE -> {
          p.nominalDate?.let { add(R.drawable.ic_event to "Due ${formatDay(it)} by the contract's schedule.") }
          if (row.kind == RowKind.OVERDUE) add(R.drawable.ic_warning to "Not paid yet, so it is shown on today until a payment arrives.")
          p.shiftedFrom?.let { add(R.drawable.ic_schedule to "Moved from ${formatDay(it)}${p.holidayName?.let { h -> " ($h)" }.orEmpty()} to a working day.") }
          when (p.amountOrigin) {
            AmountOrigin.DETECTED -> add(R.drawable.ic_autorenew to "Amount from recent payments.")
            AmountOrigin.MANUAL, AmountOrigin.EDITED -> add(R.drawable.ic_edit to "Amount set by you.")
            null -> Unit
          }
          if (p.overridden) add(R.drawable.ic_edit to "This payment was edited.")
        }
        RowKind.PENDING -> add(R.drawable.ic_schedule to "A card payment or transfer the bank hasn't booked yet.")
        RowKind.PLANNED -> add(R.drawable.ic_event to "A one-off payment you planned.")
        RowKind.BUDGET -> {
          add(R.drawable.ic_pie_chart to "What's left of this month's budget, expected to be spent by the end of the month.")
          add(R.drawable.ic_trending_down to "Spent so far: ${formatMoney(p.spent ?: Pence.ZERO)}.")
        }
      }
    }
    SheetSection("Why it's here") {
      reasons.forEach { (icon, text) ->
        Row {
          Icon(
            painterResource(icon), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(end = MoneyCat.spacing.m).size(MoneyCat.sizes.iconSmall),
          )
          Text(text, style = MaterialTheme.typography.bodyMedium)
        }
      }
    }
    if (history.isNotEmpty()) {
      val newestFirst = history.sortedByDescending { it.bookingDate }
      SheetSection("Last payments", card = false) {
        Column {
          newestFirst.forEachIndexed { i, tx ->
            CompactRow(
              headline = formatDay(tx.bookingDate),
              supporting = tx.cleanedText,
              trailing = { Amount(Pence(tx.amountPence)) },
              slice = CardSlice(first = i == 0, last = i == newestFirst.lastIndex),
            )
          }
        }
      }
    }
  }
}

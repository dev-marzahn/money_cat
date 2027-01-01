package dev.marzahn.money_cat.feature.contracts

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import dev.marzahn.money_cat.R
import dev.marzahn.money_cat.data.repo.StoredSuggestion
import dev.marzahn.money_cat.data.repo.SuggestionPayments
import dev.marzahn.money_cat.logic.model.Direction
import dev.marzahn.money_cat.logic.model.Pence
import dev.marzahn.money_cat.ui.components.ActionButton
import dev.marzahn.money_cat.ui.components.ActionKind
import androidx.compose.foundation.layout.fillMaxWidth
import dev.marzahn.money_cat.ui.components.ButtonStack
import dev.marzahn.money_cat.ui.components.Amount
import dev.marzahn.money_cat.ui.components.GroupPosition
import dev.marzahn.money_cat.ui.components.CompactRow
import dev.marzahn.money_cat.ui.components.Loading
import dev.marzahn.money_cat.ui.components.MoneySheet
import dev.marzahn.money_cat.ui.components.Monogram
import dev.marzahn.money_cat.ui.components.SectionHeader
import dev.marzahn.money_cat.ui.components.SheetHeader
import dev.marzahn.money_cat.ui.components.Tone
import dev.marzahn.money_cat.ui.format.formatDayWithYear
import dev.marzahn.money_cat.ui.format.formatMoney
import dev.marzahn.money_cat.ui.theme.MoneyCat

@Composable
fun SuggestionSheet(
  stored: StoredSuggestion,
  load: suspend () -> SuggestionPayments,
  onDismiss: () -> Unit,
  onAccept: () -> Unit,
  onReject: () -> Unit,
) {
  var payments by remember { mutableStateOf<SuggestionPayments?>(null) }
  LaunchedEffect(stored.id) { payments = load() }
  val contract = stored.suggestion.contract
  val parts = contract.parts
  MoneySheet(onDismiss, scrollable = false) {
    SheetHeader(
      contract.name,
      supporting = parts.joinToString(" · ") { "${if (parts.size > 1) "${it.label}: " else ""}${intervalLabel(it)}, ${formatMoney(it.currentAmount)}" },
      leading = { Monogram(contract.name, tone = if (contract.direction == Direction.IN) Tone.Income else Tone.Pending) },
    )
    ButtonStack(Modifier.padding(horizontal = MoneyCat.spacing.xl)) {
      ActionButton("Accept", onAccept, Modifier.fillMaxWidth(), icon = R.drawable.ic_check)
      ActionButton("Dismiss", onReject, Modifier.fillMaxWidth(), kind = ActionKind.Outlined)
    }
    val current = payments
    if (current == null) {
      Loading()
      return@MoneySheet
    }
    LazyColumn {
      item(key = "basis-title") { SectionHeader("Based on ${current.basis.size} payments") }
      itemsIndexed(current.basis, key = { _, (tx, _) -> "b:${tx.id}" }) { i, (tx, part) ->
        CompactRow(
          headline = formatDayWithYear(tx.bookingDate),
          supporting = listOfNotNull(tx.cleanedText, parts.getOrNull(part)?.label?.takeIf { parts.size > 1 }).joinToString(" · "),
          trailing = { Amount(Pence(tx.amountPence)) },
          position = GroupPosition(i, current.basis.size),
        )
      }
      if (current.leftOut.isNotEmpty()) {
        item(key = "left-title") {
          SectionHeader("Left out (${current.leftOut.size})", supporting = "Same name, but not part of this schedule")
        }
        itemsIndexed(current.leftOut, key = { _, tx -> "l:${tx.id}" }) { i, tx ->
          CompactRow(
            headline = formatDayWithYear(tx.bookingDate),
            supporting = tx.cleanedText,
            trailing = { Amount(Pence(tx.amountPence)) },
            position = GroupPosition(i, current.leftOut.size),
          )
        }
      }
    }
  }
}

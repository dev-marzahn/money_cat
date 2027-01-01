package dev.marzahn.money_cat.feature.forecast

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import dev.marzahn.money_cat.data.db.BankTransactionEntity
import dev.marzahn.money_cat.logic.model.Pence
import dev.marzahn.money_cat.ui.components.Amount
import dev.marzahn.money_cat.ui.components.EmptyState
import dev.marzahn.money_cat.ui.components.GroupPosition
import dev.marzahn.money_cat.ui.components.ListRow
import dev.marzahn.money_cat.ui.components.Loading
import dev.marzahn.money_cat.ui.components.MoneySheet
import dev.marzahn.money_cat.ui.components.Monogram
import dev.marzahn.money_cat.ui.components.SheetHeader
import dev.marzahn.money_cat.ui.format.formatDay

@Composable
fun LinkTransactionSheet(load: suspend () -> List<BankTransactionEntity>, onDismiss: () -> Unit, onPick: (BankTransactionEntity) -> Unit) {
  var candidates by remember { mutableStateOf<List<BankTransactionEntity>?>(null) }
  LaunchedEffect(Unit) { candidates = load() }
  MoneySheet(onDismiss, scrollable = false) {
    SheetHeader("Link a transaction", supporting = "Pick the payment that settles this one")
    val list = candidates
    when {
      list == null -> Loading()
      list.isEmpty() -> EmptyState("No candidates", "There are no transactions in this direction from the last 60 days.")
      else -> LazyColumn {
        itemsIndexed(list, key = { _, tx -> tx.id }) { i, tx ->
          ListRow(
            headline = tx.cleanedText,
            supporting = formatDay(tx.bookingDate),
            leading = { Monogram(tx.cleanedText) },
            trailing = { Amount(Pence(tx.amountPence)) },
            position = GroupPosition(i, list.size),
            onClick = { onPick(tx) },
          )
        }
      }
    }
  }
}

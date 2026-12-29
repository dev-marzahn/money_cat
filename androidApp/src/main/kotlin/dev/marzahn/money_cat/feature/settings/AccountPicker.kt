package dev.marzahn.money_cat.feature.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import dev.marzahn.money_cat.data.bank.RemoteAccount
import dev.marzahn.money_cat.ui.components.ChoiceRow
import dev.marzahn.money_cat.ui.components.MoneyDialog

@Composable
fun AccountPicker(accounts: List<RemoteAccount>, onPick: (RemoteAccount) -> Unit, onDismiss: () -> Unit) {
  MoneyDialog("Choose an account", onDismiss) {
    Column {
      accounts.forEach { account ->
        ChoiceRow(
          account.displayName,
          selected = false,
          onClick = { onPick(account) },
          supporting = "••••${account.accountNumber?.takeLast(4) ?: "????"} · ${account.cashAccountType ?: "account"}",
        )
      }
    }
  }
}

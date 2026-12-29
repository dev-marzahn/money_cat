package dev.marzahn.money_cat.feature.forecast

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import dev.marzahn.money_cat.R
import dev.marzahn.money_cat.data.sync.LONDON
import dev.marzahn.money_cat.logic.model.Pence
import dev.marzahn.money_cat.logic.model.PlannedPayment
import dev.marzahn.money_cat.ui.components.ActionButton
import dev.marzahn.money_cat.ui.components.ActionKind
import androidx.compose.foundation.layout.fillMaxWidth
import dev.marzahn.money_cat.ui.components.ButtonStack
import dev.marzahn.money_cat.ui.components.ChoiceChip
import dev.marzahn.money_cat.ui.components.MoneyField
import dev.marzahn.money_cat.ui.components.MoneySheet
import dev.marzahn.money_cat.ui.components.SheetHeader
import dev.marzahn.money_cat.ui.components.SheetSection
import dev.marzahn.money_cat.ui.components.TextInput
import dev.marzahn.money_cat.ui.format.editableMoney
import dev.marzahn.money_cat.ui.format.formatDay
import dev.marzahn.money_cat.ui.format.parseMoney
import dev.marzahn.money_cat.ui.format.relativeDay
import dev.marzahn.money_cat.ui.theme.MoneyCat
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.todayIn

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlannedPaymentSheet(
  existing: PlannedPayment?,
  onDismiss: () -> Unit,
  onSave: (name: String, date: LocalDate, amount: Pence) -> Unit,
  onDelete: () -> Unit,
) {
  val today = remember { Clock.System.todayIn(LONDON) }
  val tomorrow = today.plus(1, DateTimeUnit.DAY)
  val nextWeek = today.plus(7, DateTimeUnit.DAY)
  var name by remember { mutableStateOf(existing?.name.orEmpty()) }
  var amountText by remember { mutableStateOf(existing?.let { editableMoney(it.amount) }.orEmpty()) }
  var moneyIn by remember { mutableStateOf((existing?.amount?.value ?: 0) > 0) }
  var date by remember { mutableStateOf(existing?.date ?: tomorrow) }
  var picking by remember { mutableStateOf(false) }
  val amount = parseMoney(amountText)?.takeIf { it.value > 0 }
  val valid = name.isNotBlank() && amount != null
  val pad = Modifier.padding(horizontal = MoneyCat.spacing.xl)
  MoneySheet(onDismiss) {
    SheetHeader(
      if (existing == null) "Plan a payment" else "Planned payment",
      supporting = "A one-off payment the forecast should count",
    )
    TextInput(name, { name = it }, "Name", pad)
    MoneyField(amountText, { amountText = it }, "Amount", pad, isError = amountText.isNotEmpty() && amount == null)
    SheetSection("Type") {
      Row(horizontalArrangement = Arrangement.spacedBy(MoneyCat.spacing.s)) {
        ChoiceChip("Money out", !moneyIn, { moneyIn = false })
        ChoiceChip("Money in", moneyIn, { moneyIn = true })
      }
    }
    SheetSection("Expected date") {
      Row(horizontalArrangement = Arrangement.spacedBy(MoneyCat.spacing.s)) {
        Text(formatDay(date), style = MaterialTheme.typography.titleLarge)
        Text(relativeDay(date, today), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
      Row(horizontalArrangement = Arrangement.spacedBy(MoneyCat.spacing.s)) {
        ChoiceChip("Tomorrow", date == tomorrow, { date = tomorrow })
        ChoiceChip("Next week", date == nextWeek, { date = nextWeek })
        ChoiceChip("Custom date", date != tomorrow && date != nextWeek, { picking = true })
      }
    }
    ButtonStack(pad.padding(top = MoneyCat.spacing.s)) {
      ActionButton(
        "Save",
        { onSave(name, date, Pence(if (moneyIn) amount!!.value else -amount!!.value)) },
        Modifier.fillMaxWidth(),
        enabled = valid,
        icon = R.drawable.ic_check,
      )
      if (existing != null) {
        ActionButton("Mark as paid or remove", onDelete, Modifier.fillMaxWidth(), kind = ActionKind.Destructive, icon = R.drawable.ic_delete)
      }
    }
  }
  if (picking) {
    val state = rememberDatePickerState(initialSelectedDateMillis = date.atStartOfDayIn(TimeZone.UTC).toEpochMilliseconds())
    DatePickerDialog(
      onDismissRequest = { picking = false },
      confirmButton = {
        ActionButton("OK", {
          state.selectedDateMillis?.let { date = Instant.fromEpochMilliseconds(it).toLocalDateTime(TimeZone.UTC).date }
          picking = false
        }, kind = ActionKind.Text)
      },
      dismissButton = { ActionButton("Cancel", { picking = false }, kind = ActionKind.Text) },
    ) { DatePicker(state) }
  }
}

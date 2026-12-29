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
import dev.marzahn.money_cat.ui.components.ActionButton
import dev.marzahn.money_cat.ui.components.ActionKind
import androidx.compose.foundation.layout.fillMaxWidth
import dev.marzahn.money_cat.ui.components.ButtonStack
import dev.marzahn.money_cat.ui.components.ChoiceChip
import dev.marzahn.money_cat.ui.components.MoneyField
import dev.marzahn.money_cat.ui.components.MoneySheet
import dev.marzahn.money_cat.ui.components.SheetHeader
import dev.marzahn.money_cat.ui.components.SheetSection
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
fun OccurrenceEditorSheet(
  name: String,
  date: LocalDate,
  amount: Pence,
  onDismiss: () -> Unit,
  onSave: (LocalDate, Pence) -> Unit,
  onDelete: () -> Unit,
) {
  val today = remember { Clock.System.todayIn(LONDON) }
  var newDate by remember { mutableStateOf(date) }
  var amountText by remember { mutableStateOf(editableMoney(amount)) }
  var picking by remember { mutableStateOf(false) }
  val newAmount = parseMoney(amountText)
  val pad = Modifier.padding(horizontal = MoneyCat.spacing.xl)
  MoneySheet(onDismiss) {
    SheetHeader("Edit forecast", supporting = "$name · this payment only")
    MoneyField(amountText, { amountText = it }, "Amount", pad, isError = newAmount == null)
    SheetSection("Expected date") {
      Row(horizontalArrangement = Arrangement.spacedBy(MoneyCat.spacing.s)) {
        Text(formatDay(newDate), style = MaterialTheme.typography.titleLarge)
        Text(relativeDay(newDate, today), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
      val tomorrow = today.plus(1, DateTimeUnit.DAY)
      val nextWeek = today.plus(7, DateTimeUnit.DAY)
      Row(horizontalArrangement = Arrangement.spacedBy(MoneyCat.spacing.s)) {
        ChoiceChip("Tomorrow", newDate == tomorrow, { newDate = tomorrow })
        ChoiceChip("Next week", newDate == nextWeek, { newDate = nextWeek })
        ChoiceChip("Custom date", newDate != tomorrow && newDate != nextWeek && newDate != date, { picking = true })
      }
    }
    ButtonStack(pad.padding(top = MoneyCat.spacing.s)) {
      ActionButton("Save", { onSave(newDate, newAmount!!) }, Modifier.fillMaxWidth(), enabled = newAmount != null, icon = R.drawable.ic_check)
      ActionButton("Delete this payment", onDelete, Modifier.fillMaxWidth(), kind = ActionKind.Destructive, icon = R.drawable.ic_delete)
    }
  }
  if (picking) {
    val state = rememberDatePickerState(initialSelectedDateMillis = newDate.atStartOfDayIn(TimeZone.UTC).toEpochMilliseconds())
    DatePickerDialog(
      onDismissRequest = { picking = false },
      confirmButton = {
        ActionButton("OK", {
          state.selectedDateMillis?.let { newDate = Instant.fromEpochMilliseconds(it).toLocalDateTime(TimeZone.UTC).date }
          picking = false
        }, kind = ActionKind.Text)
      },
      dismissButton = { ActionButton("Cancel", { picking = false }, kind = ActionKind.Text) },
    ) { DatePicker(state) }
  }
}

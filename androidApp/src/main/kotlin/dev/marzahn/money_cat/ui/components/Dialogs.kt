package dev.marzahn.money_cat.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import dev.marzahn.money_cat.ui.theme.MoneyCat

@Composable
fun MoneyDialog(
  title: String,
  onDismiss: () -> Unit,
  confirmLabel: String = "Save",
  onConfirm: (() -> Unit)? = null,
  confirmEnabled: Boolean = true,
  destructive: Boolean = false,
  dismissLabel: String = "Cancel",
  extraAction: (@Composable () -> Unit)? = null,
  text: String? = null,
  content: (@Composable () -> Unit)? = null,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = when {
      content != null -> content
      text != null -> { { Text(text) } }
      else -> null
    },
    confirmButton = {
      if (onConfirm != null) {
        ActionButton(confirmLabel, onConfirm, kind = if (destructive) ActionKind.Destructive else ActionKind.Text, enabled = confirmEnabled)
      }
    },
    dismissButton = {
      Row {
        extraAction?.invoke()
        ActionButton(dismissLabel, onDismiss, kind = ActionKind.Text)
      }
    },
  )
}

@Composable
fun ChoiceRow(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, supporting: String? = null) {
  Row(
    modifier.fillMaxWidth().selectable(selected, onClick = onClick, role = Role.RadioButton).padding(vertical = MoneyCat.spacing.xs),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    RadioButton(selected, onClick = null, modifier = Modifier.padding(end = MoneyCat.spacing.m))
    androidx.compose.foundation.layout.Column {
      Text(label, style = MaterialTheme.typography.bodyLarge)
      if (supporting != null) Text(supporting, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
  }
}

@Composable
fun CheckRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
  Row(
    modifier.fillMaxWidth().toggleable(checked, onValueChange = onCheckedChange, role = Role.Checkbox).padding(vertical = MoneyCat.spacing.xs),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Checkbox(checked, onCheckedChange = null, modifier = Modifier.padding(end = MoneyCat.spacing.m))
    Text(label, style = MaterialTheme.typography.bodyLarge)
  }
}

@Composable
fun TextInput(
  value: String,
  onValueChange: (String) -> Unit,
  label: String,
  modifier: Modifier = Modifier,
  secret: Boolean = false,
  supporting: String? = null,
  isError: Boolean = false,
) {
  @Suppress("DEPRECATION")
  val masking = if (secret) PasswordVisualTransformation() else VisualTransformation.None
  OutlinedTextField(
    value, onValueChange,
    label = { Text(label) },
    singleLine = true,
    isError = isError,
    supportingText = supporting?.let { { Text(it) } },
    visualTransformation = masking,
    keyboardOptions = if (secret) KeyboardOptions(keyboardType = KeyboardType.Password) else KeyboardOptions.Default,
    shape = MaterialTheme.shapes.large,
    modifier = modifier.fillMaxWidth(),
  )
}

@Composable
fun MoneyField(value: String, onValueChange: (String) -> Unit, label: String, modifier: Modifier = Modifier, isError: Boolean = false) {
  OutlinedTextField(
    value, onValueChange,
    label = { Text(label) },
    prefix = { Text("£") },
    singleLine = true,
    isError = isError,
    textStyle = MoneyCat.amounts.row,
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
    shape = MaterialTheme.shapes.large,
    modifier = modifier.fillMaxWidth(),
  )
}

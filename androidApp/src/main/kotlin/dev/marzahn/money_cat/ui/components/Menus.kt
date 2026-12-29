package dev.marzahn.money_cat.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import dev.marzahn.money_cat.R
import dev.marzahn.money_cat.ui.theme.MoneyCat
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier

@Composable
fun SearchField(query: String, onQueryChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier) {
  TextField(
    value = query,
    onValueChange = onQueryChange,
    placeholder = { Text(placeholder) },
    singleLine = true,
    leadingIcon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null) },
    trailingIcon = if (query.isNotEmpty()) {
      { IconAction(R.drawable.ic_close, "Clear search", { onQueryChange("") }) }
    } else {
      null
    },
    shape = MoneyCat.shapes.pill,
    colors = TextFieldDefaults.colors(
      focusedContainerColor = CardListColors.card,
      unfocusedContainerColor = CardListColors.card,
      focusedIndicatorColor = Color.Transparent,
      unfocusedIndicatorColor = Color.Transparent,
    ),
    modifier = modifier.fillMaxWidth(),
  )
}

@Composable
fun <T> MenuChip(
  label: String,
  options: List<T>,
  selected: T?,
  optionLabel: (T) -> String,
  onSelect: (T?) -> Unit,
  modifier: Modifier = Modifier,
) {
  var expanded by remember { mutableStateOf(false) }
  Box(modifier) {
    FilterChip(
      selected = selected != null,
      onClick = { if (selected != null) onSelect(null) else expanded = true },
      label = { Text(selected?.let(optionLabel) ?: label) },
      trailingIcon = {
        Icon(
          painterResource(if (selected != null) R.drawable.ic_close else R.drawable.ic_arrow_drop_down),
          contentDescription = if (selected != null) "Clear" else null,
          modifier = Modifier.size(MoneyCat.sizes.iconSmall),
        )
      },
    )
    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
      for (option in options) {
        DropdownMenuItem(text = { Text(optionLabel(option)) }, onClick = {
          onSelect(option)
          expanded = false
        })
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> OptionPicker(
  label: String,
  options: List<T>,
  selected: T?,
  optionLabel: (T) -> String,
  onSelect: (T) -> Unit,
  modifier: Modifier = Modifier,
) {
  var expanded by remember { mutableStateOf(false) }
  ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }, modifier = modifier) {
    OutlinedTextField(
      value = selected?.let(optionLabel).orEmpty(),
      onValueChange = {},
      readOnly = true,
      label = { Text(label) },
      trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
      modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
    )
    ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
      for (option in options) {
        DropdownMenuItem(text = { Text(optionLabel(option)) }, onClick = {
          onSelect(option)
          expanded = false
        })
      }
    }
  }
}

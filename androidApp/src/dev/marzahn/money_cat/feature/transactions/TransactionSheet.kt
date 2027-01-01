package dev.marzahn.money_cat.feature.transactions

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import dev.marzahn.money_cat.R
import dev.marzahn.money_cat.data.db.CategoryEntity
import dev.marzahn.money_cat.data.repo.TransactionView
import dev.marzahn.money_cat.logic.model.CategoryId
import dev.marzahn.money_cat.logic.model.Contract
import dev.marzahn.money_cat.logic.model.ContractPart
import dev.marzahn.money_cat.logic.model.Direction
import dev.marzahn.money_cat.logic.model.PartId
import dev.marzahn.money_cat.logic.model.Pence
import dev.marzahn.money_cat.ui.components.ActionButton
import dev.marzahn.money_cat.ui.components.ActionKind
import androidx.compose.foundation.layout.fillMaxWidth
import dev.marzahn.money_cat.ui.components.ButtonStack
import dev.marzahn.money_cat.ui.components.Amount
import dev.marzahn.money_cat.ui.components.CheckRow
import dev.marzahn.money_cat.ui.components.MoneySheet
import dev.marzahn.money_cat.ui.components.Monogram
import dev.marzahn.money_cat.ui.components.OptionPicker
import dev.marzahn.money_cat.ui.components.SheetHeader
import dev.marzahn.money_cat.ui.components.SheetSection
import dev.marzahn.money_cat.ui.components.StatusChip
import dev.marzahn.money_cat.ui.components.TextInput
import dev.marzahn.money_cat.ui.components.Tone
import dev.marzahn.money_cat.ui.format.formatDay
import dev.marzahn.money_cat.ui.theme.MoneyCat

@Composable
fun TransactionSheet(
  tx: TransactionView,
  categories: List<CategoryEntity>,
  contracts: List<Contract>,
  currentContract: Contract?,
  onDismiss: () -> Unit,
  onCategory: (CategoryId, Boolean) -> Unit,
  onRename: (String) -> Unit,
  onLink: (PartId) -> Unit,
  onRemoveFromContract: () -> Unit,
  onCreateContract: () -> Unit,
  onOpenContract: (Long) -> Unit,
) {
  val row = tx.row
  var category by remember { mutableStateOf(categories.firstOrNull { it.id == row.categoryId }) }
  var saveAsRule by remember { mutableStateOf(false) }
  var name by remember { mutableStateOf(tx.displayName) }
  val direction = if (row.amountPence < 0) Direction.OUT else Direction.IN
  val sameDirection = contracts.filter { it.direction == direction }
  var contract by remember { mutableStateOf<Contract?>(null) }
  var part by remember { mutableStateOf<ContractPart?>(null) }
  MoneySheet(onDismiss) {
    SheetHeader(
      title = tx.displayName,
      supporting = "${formatDay(row.bookingDate)} · ${row.counterpartyRaw}",
      leading = { Monogram(tx.displayName, tone = if (row.amountPence > 0) Tone.Income else Tone.Secondary, size = MoneyCat.sizes.avatarLarge) },
      amount = { Amount(Pence(row.amountPence), style = MoneyCat.amounts.large) },
      chips = {
        StatusChip("Booked", icon = R.drawable.ic_check)
        if (currentContract != null) StatusChip("Contract", tone = Tone.Primary, icon = R.drawable.ic_autorenew)
        if (row.categoryNeedsReview) StatusChip("Check category", tone = Tone.Warning)
      },
    )

    SheetSection("Category") {
      OptionPicker("Category", categories, category, { it.name }, { category = it })
      CheckRow("Always use for \"${row.cleanedText}\"", saveAsRule, { saveAsRule = it })
      ActionButton(
        "Set category",
        { category?.let { onCategory(CategoryId(it.id), saveAsRule) } },
        Modifier.fillMaxWidth(),
        kind = ActionKind.Tonal,
        enabled = category != null,
        icon = R.drawable.ic_label,
      )
    }

    SheetSection("Name") {
      TextInput(name, { name = it }, "Name", supporting = "Renames every transaction matching \"${row.cleanedText}\".")
      ActionButton("Rename", { onRename(name.trim()) }, Modifier.fillMaxWidth(), kind = ActionKind.Tonal, enabled = name.isNotBlank() && name != tx.displayName, icon = R.drawable.ic_edit)
    }

    SheetSection("Contract") {
      if (currentContract != null) {
        Text("Part of \"${currentContract.name}\"", style = MaterialTheme.typography.bodyLarge)
        ButtonStack {
          ActionButton("Open contract", { onOpenContract(currentContract.id.value) }, Modifier.fillMaxWidth(), kind = ActionKind.Tonal, icon = R.drawable.ic_autorenew)
          ActionButton("Remove from contract", onRemoveFromContract, Modifier.fillMaxWidth(), kind = ActionKind.Destructive, icon = R.drawable.ic_block)
        }
      } else {
        Text("Not part of a contract.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
      val others = sameDirection.filter { it.id != currentContract?.id }
      if (others.isNotEmpty()) {
        OptionPicker(if (currentContract == null) "Add to contract" else "Add to another contract", others, contract, { it.name }, {
          contract = it
          part = it.parts.singleOrNull()
        })
        val parts = contract?.parts.orEmpty()
        if (parts.size > 1) OptionPicker("Part", parts, part, { it.label }, { part = it })
        if (contract != null) {
          ActionButton("Add", { part?.let { onLink(it.id) } }, Modifier.fillMaxWidth(), kind = ActionKind.Tonal, enabled = part != null, icon = R.drawable.ic_link)
        }
      }
      if (currentContract == null) {
        ActionButton("Create new contract", onCreateContract, Modifier.padding(top = MoneyCat.spacing.xs).fillMaxWidth(), kind = ActionKind.Primary, icon = R.drawable.ic_add)
      }
    }
  }
}

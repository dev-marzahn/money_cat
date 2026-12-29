package dev.marzahn.money_cat.feature.contracts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.marzahn.money_cat.R
import dev.marzahn.money_cat.data.db.CategoryEntity
import dev.marzahn.money_cat.data.sync.LONDON
import dev.marzahn.money_cat.feature.forecast.OccurrenceEditorSheet
import dev.marzahn.money_cat.logic.forecast.RowKind
import dev.marzahn.money_cat.logic.model.CategoryId
import dev.marzahn.money_cat.logic.model.ContractPart
import dev.marzahn.money_cat.logic.model.Direction
import dev.marzahn.money_cat.logic.model.Frequency
import dev.marzahn.money_cat.logic.model.IntervalUnit
import dev.marzahn.money_cat.logic.model.Pence
import dev.marzahn.money_cat.logic.model.TransactionId
import dev.marzahn.money_cat.logic.schedule.monthlyCost
import dev.marzahn.money_cat.ui.components.ActionButton
import dev.marzahn.money_cat.ui.components.ActionKind
import dev.marzahn.money_cat.ui.components.Amount
import dev.marzahn.money_cat.ui.components.AmountTone
import dev.marzahn.money_cat.ui.components.ChoiceChip
import dev.marzahn.money_cat.ui.components.ChoiceRow
import dev.marzahn.money_cat.ui.components.CompactRow
import dev.marzahn.money_cat.ui.components.DetailHeader
import dev.marzahn.money_cat.ui.components.GroupPosition
import dev.marzahn.money_cat.ui.components.IconAction
import dev.marzahn.money_cat.ui.components.IconBadge
import dev.marzahn.money_cat.ui.components.ListRow
import dev.marzahn.money_cat.ui.components.Loading
import dev.marzahn.money_cat.ui.components.MoneyDialog
import dev.marzahn.money_cat.ui.components.MoneyField
import dev.marzahn.money_cat.ui.components.MoneyTopBar
import dev.marzahn.money_cat.ui.components.Monogram
import dev.marzahn.money_cat.ui.components.RowEmphasis
import dev.marzahn.money_cat.ui.components.SectionHeader
import dev.marzahn.money_cat.ui.components.StatusChip
import dev.marzahn.money_cat.ui.components.SwitchRow
import dev.marzahn.money_cat.ui.components.TextInput
import dev.marzahn.money_cat.ui.components.Tone
import dev.marzahn.money_cat.ui.components.ValueRow
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import dev.marzahn.money_cat.ui.components.CardSlice
import dev.marzahn.money_cat.ui.components.CardTone
import dev.marzahn.money_cat.ui.components.Eyebrow
import dev.marzahn.money_cat.ui.components.PaymentBar
import dev.marzahn.money_cat.ui.components.PaymentBars
import dev.marzahn.money_cat.ui.components.SectionCard
import dev.marzahn.money_cat.ui.format.formatMonthName
import kotlinx.datetime.LocalDate
import dev.marzahn.money_cat.ui.format.editableMoney
import dev.marzahn.money_cat.ui.format.formatDay
import dev.marzahn.money_cat.ui.format.formatMoney
import dev.marzahn.money_cat.ui.format.parseMoney
import dev.marzahn.money_cat.ui.format.relativeDay
import dev.marzahn.money_cat.ui.theme.MoneyCat
import kotlin.time.Clock
import kotlinx.datetime.Month
import kotlinx.datetime.todayIn
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

private sealed interface Editing {
  data object Name : Editing

  data object Category : Editing

  data class PartLabel(val part: ContractPart) : Editing

  data class Amount(val part: ContractPart) : Editing

  data class Frequency(val part: ContractPart) : Editing

  data class SkippedMonths(val part: ContractPart) : Editing

  data class Forecast(val payment: UpcomingPayment) : Editing

  data class Payment(val payment: ContractPayment) : Editing

  data object Remove : Editing
}

private const val SHOWN_PAYMENTS = 6
private const val SHOWN_UPCOMING = 3

@Composable
fun ContractDetailScreen(contractId: Long, onBack: () -> Unit) {
  val vm: ContractDetailViewModel = koinViewModel(key = "contract-$contractId") { parametersOf(contractId) }
  val detail by vm.detail.collectAsStateWithLifecycle()
  val categories by vm.categories.collectAsStateWithLifecycle()
  var editing by remember { mutableStateOf<Editing?>(null) }
  var showAll by remember { mutableStateOf(false) }
  val today = remember { Clock.System.todayIn(LONDON) }

  Scaffold(
    topBar = { MoneyTopBar("Contract", onBack = onBack) { IconAction(R.drawable.ic_edit, "Edit name", { editing = Editing.Name }) } },
  ) { padding ->
    val d = detail ?: return@Scaffold Loading(Modifier.padding(padding))
    val c = d.contract
    val categoryName = categories.firstOrNull { it.id == c.categoryId?.value }?.name ?: "None"
    val next = d.upcoming.firstOrNull()
    LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(bottom = MoneyCat.spacing.xl)) {
      item(key = "header") {
        DetailHeader(
          title = c.name,
          supporting = when {
            d.isCancelled -> "Cancelled: no more payments expected"
            next != null -> "Next ${formatDay(next.date)} · ${relativeDay(next.date, today)}"
            else -> null
          },
          leading = {
            Monogram(c.name, tone = if (c.direction == Direction.IN) Tone.Income else Tone.Secondary, size = MoneyCat.sizes.avatarLarge)
          },
          amount = {
            val sign = if (c.direction == Direction.OUT) -1 else 1
            val shown = if (c.parts.size == 1) c.parts.single().currentAmount else monthlyCost(c)
            Amount(Pence(sign * shown.value), style = MoneyCat.amounts.large)
          },
          chips = {
            if (c.parts.size == 1) {
              StatusChip(intervalLabel(c.parts.single()), tone = Tone.Primary, icon = R.drawable.ic_autorenew)
            } else {
              StatusChip("${c.parts.size} parts · monthly average shown", tone = Tone.Primary, icon = R.drawable.ic_autorenew)
            }
            if (c.isSalary) StatusChip("Salary", tone = Tone.Income, icon = R.drawable.ic_event)
            if (d.isCancelled) StatusChip("Cancelled", icon = R.drawable.ic_block)
          },
          modifier = Modifier.padding(top = MoneyCat.spacing.s),
        )
      }

      if (next != null) {
        item(key = "next") {
          NextPaymentCard(next, d.payments, today) { editing = Editing.Forecast(next) }
        }
      }
      val later = d.upcoming.drop(1).take(SHOWN_UPCOMING - 1)
      if (later.isNotEmpty()) {
        item(key = "upcoming-title") { SectionHeader("Then", supporting = "Tap one to edit or delete just that payment") }
        val upcoming = later
        itemsIndexed(upcoming, key = { _, u -> "u:${u.row.key}" }) { i, u ->
          val overdue = u.row.kind == RowKind.OVERDUE
          CompactRow(
            headline = formatDay(u.date),
            supporting = if (overdue) u.row.provenance.nominalDate?.let { "Was due ${formatDay(it)}" } else relativeDay(u.date, today),
            tags = if (overdue) {
              { StatusChip("Overdue", tone = Tone.Warning) }
            } else {
              null
            },
            leading = { IconBadge(if (overdue) R.drawable.ic_warning else R.drawable.ic_event, tone = if (overdue) Tone.Warning else Tone.Primary) },
            trailing = { Amount(u.row.amount, tone = AmountTone.Muted) },
            emphasis = if (overdue) RowEmphasis.Warning else RowEmphasis.Normal,
            slice = CardSlice(first = i == 0, last = i == upcoming.lastIndex),
            onClick = { editing = Editing.Forecast(u) },
          )
        }
      }

      item(key = "details-title") { SectionHeader("Details") }
      val single = c.parts.singleOrNull()
      val detailRows = buildList<@Composable (GroupPosition) -> Unit> {
        if (single != null) addAll(partRows(single) { editing = it })
        add { pos -> ValueRow("Category", categoryName, { editing = Editing.Category }, position = pos) }
        if (c.direction == Direction.IN) {
          add { pos -> SwitchRow("Salary", c.isSalary, vm::setSalary, position = pos, supporting = "Use it for the payday summary") }
        }
      }
      itemsIndexed(detailRows, key = { i, _ -> "detail:$i" }) { i, row -> row(GroupPosition(i, detailRows.size)) }

      if (c.parts.size > 1) {
        for (part in c.parts) {
          item(key = "part-title:${part.id.value}") {
            SectionHeader(part.label, supporting = "Part", trailing = {
              IconAction(R.drawable.ic_edit, "Rename part", { editing = Editing.PartLabel(part) })
              IconAction(R.drawable.ic_delete, "Remove part", { vm.removePart(part.id) }, tint = MaterialTheme.colorScheme.error)
            })
          }
          val rows = partRows(part) { editing = it }
          itemsIndexed(rows, key = { i, _ -> "part:${part.id.value}:$i" }) { i, row -> row(GroupPosition(i, rows.size)) }
        }
      }
      item(key = "add-part") {
        ListRow(
          headline = "Add a part",
          supporting = "For payments with two schedules, like council tax's first instalment",
          leading = { IconBadge(R.drawable.ic_add, tone = Tone.Primary) },
          onClick = vm::addPart,
          modifier = Modifier.padding(top = MoneyCat.spacing.s),
        )
      }

      item(key = "payments-title") {
        SectionHeader("Payments", supporting = "${d.payments.size} booked · tap one to remove it from the contract")
      }
      val shown = if (showAll) d.payments else d.payments.take(SHOWN_PAYMENTS)
      itemsIndexed(shown, key = { _, p -> "p:${p.transaction.row.id}" }) { i, payment ->
        CompactRow(
          headline = formatDay(payment.transaction.row.bookingDate),
          supporting = payment.transaction.displayName.takeIf { it != c.name },
          leading = { IconBadge(R.drawable.ic_check, tone = Tone.Secondary) },
          trailing = { Amount(Pence(payment.transaction.row.amountPence)) },
          slice = CardSlice(first = i == 0, last = i == shown.lastIndex),
          onClick = { editing = Editing.Payment(payment) },
        )
      }
      if (!showAll && d.payments.size > SHOWN_PAYMENTS) {
        item(key = "show-all") {
          ActionButton(
            "Show all ${d.payments.size} payments", { showAll = true },
            Modifier.padding(horizontal = MoneyCat.spacing.gutter, vertical = MoneyCat.spacing.s), kind = ActionKind.Text,
          )
        }
      }

      if (d.excluded.isNotEmpty()) {
        item(key = "excluded-title") { SectionHeader("Excluded transactions", supporting = "Same recipient, but not part of this contract") }
        itemsIndexed(d.excluded, key = { _, x -> "x:${x.transaction.row.id}:${x.partId.value}" }) { i, excluded ->
          ListRow(
            headline = formatDay(excluded.transaction.row.bookingDate),
            supporting = excluded.transaction.displayName,
            leading = { IconBadge(R.drawable.ic_block, tone = Tone.Neutral) },
            trailing = {
              Column(horizontalAlignment = Alignment.End) {
                Amount(Pence(excluded.transaction.row.amountPence), tone = AmountTone.Muted)
                ActionButton("Add back", { vm.addBack(TransactionId(excluded.transaction.row.id), excluded.partId) }, kind = ActionKind.Text)
              }
            },
            position = GroupPosition(i, d.excluded.size),
          )
        }
      }

      item(key = "settings-title") { SectionHeader("Settings") }
      item(key = "cancelled") {
        SwitchRow(
          "Contract is cancelled", d.isCancelled, vm::setCancelled,
          position = GroupPosition(0, 2), supporting = "No more payments are expected from today",
        )
      }
      item(key = "remove") {
        ListRow(
          headline = "Remove contract",
          supporting = "Its payments become ordinary transactions",
          leading = { IconBadge(R.drawable.ic_delete, tone = Tone.Error) },
          position = GroupPosition(1, 2),
          onClick = { editing = Editing.Remove },
        )
      }
    }

    when (val e = editing) {
      Editing.Name -> TextDialog("Name", c.name, onDismiss = { editing = null }) {
        vm.rename(it)
        editing = null
      }
      is Editing.PartLabel -> TextDialog("Part name", e.part.label, onDismiss = { editing = null }) {
        vm.renamePart(e.part.id, it)
        editing = null
      }
      Editing.Category -> CategoryDialog(categories, c.categoryId, onDismiss = { editing = null }) {
        vm.setCategory(it)
        editing = null
      }
      is Editing.Amount -> AmountDialog(e.part, onDismiss = { editing = null }) {
        vm.setAmount(e.part.id, it)
        editing = null
      }
      is Editing.Frequency -> FrequencyDialog(Frequency.of(e.part.schedule), onDismiss = { editing = null }) {
        vm.setFrequency(e.part.id, it)
        editing = null
      }
      is Editing.SkippedMonths -> MonthsDialog(e.part.schedule.excludedMonths, onDismiss = { editing = null }) {
        vm.setSkippedMonths(e.part.id, it)
        editing = null
      }
      is Editing.Forecast -> {
        val p = e.payment.row.provenance
        OccurrenceEditorSheet(
          name = c.name,
          date = e.payment.date,
          amount = e.payment.row.amount,
          onDismiss = { editing = null },
          onSave = { date, amount ->
            if (p.partId != null && p.nominalDate != null) vm.editForecast(p.partId!!, p.nominalDate!!, date, amount)
            editing = null
          },
          onDelete = {
            if (p.partId != null && p.nominalDate != null) vm.deleteForecast(p.partId!!, p.nominalDate!!)
            editing = null
          },
        )
      }
      is Editing.Payment -> MoneyDialog(
        title = "${formatDay(e.payment.transaction.row.bookingDate)} · ${formatMoney(Pence(e.payment.transaction.row.amountPence))}",
        onDismiss = { editing = null },
        text = "Remove from contract? It then no longer counts for this contract's forecast or amount.",
        confirmLabel = "Remove from contract",
        destructive = true,
        onConfirm = {
          vm.removeFromContract(TransactionId(e.payment.transaction.row.id))
          editing = null
        },
      )
      Editing.Remove -> MoneyDialog(
        title = "Remove contract?",
        onDismiss = { editing = null },
        text = "Its payments become ordinary transactions again. To keep it but expect no more payments, mark it as cancelled.",
        confirmLabel = "Remove",
        destructive = true,
        onConfirm = { vm.delete(onBack) },
      )
      null -> Unit
    }
  }
}

private const val SHOWN_BARS = 6

@Composable
private fun NextPaymentCard(next: UpcomingPayment, payments: List<ContractPayment>, today: LocalDate, onClick: () -> Unit) {
  val overdue = next.row.kind == RowKind.OVERDUE
  val recent = payments.sortedByDescending { it.transaction.row.bookingDate }.take(SHOWN_BARS).reversed()
  SectionCard(tone = CardTone.List, onClick = onClick) {
    Row(verticalAlignment = Alignment.Bottom) {
      Column(Modifier.weight(1f)) {
        Eyebrow(if (overdue) "Overdue payment" else "Next payment")
        Text(formatDay(next.date), style = MaterialTheme.typography.titleLarge)
        Text(
          if (overdue) next.row.provenance.nominalDate?.let { "Was due ${formatDay(it)} · tap to edit or delete it" }.orEmpty()
          else "${relativeDay(next.date, today)} · tap to edit or delete it",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Amount(next.row.amount, style = MoneyCat.amounts.medium)
    }
    if (recent.isNotEmpty()) {
      PaymentBars(
        paid = recent.map { PaymentBar(Pence(it.transaction.row.amountPence), formatMonthName(it.transaction.row.bookingDate).take(3)) },
        next = PaymentBar(next.row.amount, formatMonthName(next.date).take(3)),
        description = "Last ${recent.size} payments: " +
          recent.joinToString { "${formatMoney(Pence(it.transaction.row.amountPence))} on ${formatDay(it.transaction.row.bookingDate)}" } +
          ". Next: ${formatMoney(next.row.amount)} on ${formatDay(next.date)}.",
      )
    }
  }
}

private fun partRows(part: ContractPart, onEdit: (Editing) -> Unit): List<@Composable (GroupPosition) -> Unit> = buildList {
  add { pos ->
    ValueRow(
      "Amount", formatMoney(part.currentAmount), { onEdit(Editing.Amount(part)) }, position = pos,
      supporting = if (part.amountAuto) "Detected from the latest payment" else "Set by you",
    )
  }
  add { pos -> ValueRow("Frequency", intervalLabel(part), { onEdit(Editing.Frequency(part)) }, position = pos) }
  if (part.schedule.intervalUnit == IntervalUnit.MONTH) {
    val months = part.schedule.excludedMonths.sortedBy { it.ordinal }.joinToString { monthLabel(it) }.ifEmpty { "None" }
    add { pos -> ValueRow("Skipped months", months, { onEdit(Editing.SkippedMonths(part)) }, position = pos) }
  }
}

@Composable
private fun TextDialog(title: String, initial: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
  var text by remember { mutableStateOf(initial) }
  MoneyDialog(title, onDismiss, onConfirm = { onSave(text) }, confirmEnabled = text.isNotBlank()) {
    TextInput(text, { text = it }, title)
  }
}

@Composable
private fun AmountDialog(part: ContractPart, onDismiss: () -> Unit, onSave: (Pence?) -> Unit) {
  var auto by remember { mutableStateOf(part.amountAuto) }
  var text by remember { mutableStateOf(editableMoney(part.currentAmount)) }
  val manual = parseMoney(text)
  MoneyDialog(
    "What amount should the contract have?", onDismiss,
    onConfirm = { onSave(if (auto) null else manual) }, confirmEnabled = auto || manual != null,
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(MoneyCat.spacing.xs)) {
      ChoiceRow("Detect automatically", auto, { auto = true }, supporting = "Follows the latest payment.")
      ChoiceRow("Set manually", !auto, { auto = false }, supporting = "From today on.")
      if (!auto) MoneyField(text, { text = it }, "Amount", isError = manual == null)
    }
  }
}

@Composable
private fun FrequencyDialog(current: Frequency?, onDismiss: () -> Unit, onSave: (Frequency) -> Unit) {
  MoneyDialog("Frequency", onDismiss) {
    Column(Modifier.verticalScroll(rememberScrollState())) {
      Frequency.entries.forEach { f -> ChoiceRow(frequencyLabel(f), f == current, { onSave(f) }) }
    }
  }
}

@Composable
private fun CategoryDialog(categories: List<CategoryEntity>, current: CategoryId?, onDismiss: () -> Unit, onSave: (CategoryId?) -> Unit) {
  MoneyDialog("Category", onDismiss) {
    Column(Modifier.verticalScroll(rememberScrollState())) {
      ChoiceRow("None", current == null, { onSave(null) })
      categories.forEach { c -> ChoiceRow(c.name, c.id == current?.value, { onSave(CategoryId(c.id)) }) }
    }
  }
}

@Composable
private fun MonthsDialog(current: Set<Month>, onDismiss: () -> Unit, onSave: (Set<Month>) -> Unit) {
  var months by remember { mutableStateOf(current) }
  MoneyDialog("Skipped months", onDismiss, onConfirm = { onSave(months) }) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(MoneyCat.spacing.s)) {
      Month.entries.forEach { m ->
        ChoiceChip(monthLabel(m), m in months, { months = if (m in months) months - m else months + m })
      }
    }
  }
}

private fun monthLabel(month: Month) = month.name.take(3).lowercase().replaceFirstChar(Char::uppercase)

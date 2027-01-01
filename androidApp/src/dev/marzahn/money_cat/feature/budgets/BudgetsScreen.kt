package dev.marzahn.money_cat.feature.budgets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import dev.marzahn.money_cat.data.repo.BudgetView
import dev.marzahn.money_cat.logic.model.CategoryId
import dev.marzahn.money_cat.logic.model.Pence
import dev.marzahn.money_cat.ui.components.ActionButton
import dev.marzahn.money_cat.ui.components.ActionKind
import dev.marzahn.money_cat.ui.components.Amount
import dev.marzahn.money_cat.ui.components.AmountTone
import dev.marzahn.money_cat.ui.components.BudgetMeter
import dev.marzahn.money_cat.ui.components.EmptyState
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import dev.marzahn.money_cat.ui.components.BudgetPace
import dev.marzahn.money_cat.ui.components.CardTone
import dev.marzahn.money_cat.ui.components.IconBadge
import dev.marzahn.money_cat.ui.components.SectionCard
import dev.marzahn.money_cat.ui.format.formatDay
import dev.marzahn.money_cat.ui.format.formatWholePounds
import dev.marzahn.money_cat.data.sync.LONDON
import dev.marzahn.money_cat.ui.components.ListRow
import dev.marzahn.money_cat.ui.components.Monogram
import dev.marzahn.money_cat.ui.components.budgetPace
import dev.marzahn.money_cat.ui.format.formatMonthName
import kotlin.time.Clock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn
import dev.marzahn.money_cat.ui.components.Loading
import dev.marzahn.money_cat.ui.components.MainActionButton
import dev.marzahn.money_cat.ui.components.MoneyDialog
import dev.marzahn.money_cat.ui.components.MoneyField
import dev.marzahn.money_cat.ui.components.MoneyTopBar
import dev.marzahn.money_cat.ui.components.OptionPicker
import dev.marzahn.money_cat.ui.components.SectionHeader
import dev.marzahn.money_cat.ui.components.Stat
import dev.marzahn.money_cat.ui.components.StatusChip
import dev.marzahn.money_cat.ui.components.SummaryCard
import dev.marzahn.money_cat.ui.components.Tone
import dev.marzahn.money_cat.ui.format.editableMoney
import dev.marzahn.money_cat.ui.format.formatMoney
import dev.marzahn.money_cat.ui.format.parseMoney
import dev.marzahn.money_cat.ui.theme.MoneyCat
import org.koin.compose.viewmodel.koinViewModel

private data class Editing(val budget: BudgetView?)

@Composable
fun BudgetsScreen(vm: BudgetsViewModel = koinViewModel()) {
  val budgets by vm.budgetList.collectAsStateWithLifecycle()
  val categories by vm.categories.collectAsStateWithLifecycle()
  var editing by remember { mutableStateOf<Editing?>(null) }
  val today = remember { Clock.System.todayIn(LONDON) }
  Scaffold(topBar = { MoneyTopBar("Budgets") }) { padding ->
    val list = budgets ?: return@Scaffold Loading(Modifier.padding(padding))
    LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(bottom = MoneyCat.spacing.xl)) {
      if (list.isEmpty()) {
        item(key = "empty") {
          EmptyState(
            "No budgets yet",
            "Budgets cover spending contracts can't predict, like groceries. What's left of each is taken off the forecast.",
            actionLabel = "Add a budget",
            onAction = { editing = Editing(null) },
          )
        }
        return@LazyColumn
      }
      val daysInMonth = LocalDate(today.year, today.month, 1).plus(1, DateTimeUnit.MONTH).minus(1, DateTimeUnit.DAY).day
      val daysLeft = daysInMonth - today.day
      item(key = "summary", contentType = "summary") {
        val total = list.sumOf { it.amount.value }
        val spent = list.sumOf { it.spent.value }
        val reset = LocalDate(today.year, today.month, 1).plus(1, DateTimeUnit.MONTH)
        SectionCard(tone = CardTone.List) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(R.drawable.ic_event, tone = Tone.Secondary)
            Column(Modifier.weight(1f).padding(horizontal = MoneyCat.spacing.m)) {
              Text("Resetting in", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
              Text(
                "${daysLeft + 1} ${if (daysLeft == 0) "day" else "days"}, on ${formatDay(reset)}",
                style = MaterialTheme.typography.titleSmall,
              )
            }
            Column(horizontalAlignment = Alignment.End) {
              Text("Left of ${formatMoney(Pence(total))}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
              Amount(
                Pence(list.sumOf { it.left.value }),
                style = MoneyCat.amounts.row,
                tone = if (spent > total) AmountTone.Negative else AmountTone.Income,
                signed = false,
              )
            }
          }
        }
      }
      item(key = "title", contentType = "section") {
        SectionHeader(
          formatMonthName(today),
          supporting = "The tick is today: spending left of it is on track. Tap a budget to change or delete it.",
        )
      }
      items(list, key = { b -> b.id.value }, contentType = { "budget" }) { budget ->
        BudgetCard(budget, budgetPace(budget.spent, budget.amount, today.day, daysInMonth), daysLeft + 1) { editing = Editing(budget) }
      }
      item(key = "new", contentType = "new") {
        SectionCard(tone = CardTone.List, onClick = { editing = Editing(null) }) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MoneyCat.spacing.m)) {
            Icon(painterResource(R.drawable.ic_add), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text("New budget", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
          }
        }
      }
    }
  }
  editing?.let { e ->
    BudgetDialog(
      budget = e.budget,
      categories = categories.filter { c -> e.budget?.categoryId?.value == c.id || budgets.orEmpty().none { it.categoryId.value == c.id } },
      onDismiss = { editing = null },
      onSave = { category, amount ->
        vm.save(CategoryId(category.id), amount, e.budget?.id)
        editing = null
      },
      onDelete = {
        e.budget?.let { vm.delete(it.id) }
        editing = null
      },
    )
  }
}

@Composable
private fun BudgetCard(budget: BudgetView, pace: BudgetPace, daysToSpend: Int, onClick: () -> Unit) {
  val status = when {
    pace.over -> "Over budget"
    pace.ahead -> "Spending faster than the month"
    else -> "On track"
  }
  val statusColor = when {
    pace.over -> MaterialTheme.colorScheme.error
    pace.ahead -> MoneyCat.colors.warning
    else -> MaterialTheme.colorScheme.onSurfaceVariant
  }
  SectionCard(tone = CardTone.List, onClick = onClick) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Monogram(budget.categoryName, tone = if (pace.over) Tone.Error else if (pace.ahead) Tone.Warning else Tone.Secondary)
      Column(Modifier.weight(1f).padding(start = MoneyCat.spacing.m)) {
        Text(budget.categoryName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(status, style = MaterialTheme.typography.bodySmall, color = statusColor)
      }
      Column(horizontalAlignment = Alignment.End) {
        Amount(budget.left, style = MoneyCat.amounts.medium, tone = if (pace.over) AmountTone.Negative else AmountTone.Neutral, signed = false)
        val perDay = if (budget.left.value > 0) "about ${formatWholePounds(Pence(budget.left.value / daysToSpend))} a day" else "left"
        Text(perDay, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
    }
    Column(verticalArrangement = Arrangement.spacedBy(MoneyCat.spacing.xs)) {
      BudgetMeter(pace)
      Row {
        Text("${formatMoney(budget.spent)} spent", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text("${formatMoney(budget.amount)} budget", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
    }
    if (pace.over) StatusChip("Over by ${formatMoney(budget.spent - budget.amount)}", tone = Tone.Error, icon = R.drawable.ic_warning)
  }
}

@Composable
private fun BudgetDialog(
  budget: BudgetView?,
  categories: List<CategoryEntity>,
  onDismiss: () -> Unit,
  onSave: (CategoryEntity, Pence) -> Unit,
  onDelete: () -> Unit,
) {
  var category by remember { mutableStateOf(categories.firstOrNull { it.id == budget?.categoryId?.value }) }
  var amount by remember { mutableStateOf(budget?.amount?.let(::editableMoney).orEmpty()) }
  val pence = parseMoney(amount)
  MoneyDialog(
    title = if (budget == null) "New budget" else "Edit budget",
    onDismiss = onDismiss,
    onConfirm = { onSave(category!!, pence!!) },
    confirmEnabled = category != null && pence != null,
    extraAction = if (budget != null) {
      { ActionButton("Delete", onDelete, kind = ActionKind.Destructive) }
    } else {
      null
    },
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(MoneyCat.spacing.s)) {
      OptionPicker("Category", categories, category, { it.name }, { category = it })
      MoneyField(amount, { amount = it }, "Per month", isError = amount.isNotEmpty() && pence == null)
    }
  }
}

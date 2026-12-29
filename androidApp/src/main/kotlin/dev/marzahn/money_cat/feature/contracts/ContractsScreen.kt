package dev.marzahn.money_cat.feature.contracts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.marzahn.money_cat.R
import dev.marzahn.money_cat.data.repo.StoredSuggestion
import dev.marzahn.money_cat.data.sync.LONDON
import dev.marzahn.money_cat.logic.model.Contract
import dev.marzahn.money_cat.logic.model.Direction
import dev.marzahn.money_cat.logic.model.Pence
import dev.marzahn.money_cat.logic.schedule.monthlyCost
import dev.marzahn.money_cat.logic.schedule.paymentsPerYear
import dev.marzahn.money_cat.ui.components.ActionButton
import dev.marzahn.money_cat.ui.components.ActionKind
import androidx.compose.foundation.layout.offset
import dev.marzahn.money_cat.ui.components.Amount
import dev.marzahn.money_cat.ui.components.AmountTone
import dev.marzahn.money_cat.ui.components.CardListColors
import dev.marzahn.money_cat.ui.components.CardSlice
import dev.marzahn.money_cat.ui.components.CardTone
import dev.marzahn.money_cat.ui.components.CompactRow
import dev.marzahn.money_cat.ui.components.EmptyState
import dev.marzahn.money_cat.ui.format.formatMonthName
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.plus
import dev.marzahn.money_cat.ui.components.Loading
import dev.marzahn.money_cat.ui.components.MoneyTopBar
import dev.marzahn.money_cat.ui.components.Monogram
import dev.marzahn.money_cat.ui.components.SectionCard
import dev.marzahn.money_cat.ui.components.SectionHeader
import dev.marzahn.money_cat.ui.components.Stat
import dev.marzahn.money_cat.ui.components.StatusChip
import dev.marzahn.money_cat.ui.components.SummaryCard
import dev.marzahn.money_cat.ui.components.Tone
import dev.marzahn.money_cat.ui.format.formatDay
import dev.marzahn.money_cat.ui.format.formatMoney
import dev.marzahn.money_cat.ui.theme.MoneyCat
import kotlin.time.Clock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.todayIn
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun ContractsScreen(onOpen: (Long) -> Unit, vm: ContractsViewModel = koinViewModel()) {
  val suggestions by vm.suggestions.collectAsStateWithLifecycle()
  val contracts by vm.contracts.collectAsStateWithLifecycle()
  val nextDates by vm.nextDates.collectAsStateWithLifecycle()
  val today = remember { Clock.System.todayIn(LONDON) }
  var checking by remember { mutableStateOf<StoredSuggestion?>(null) }
  checking?.let { stored ->
    SuggestionSheet(
      stored,
      load = { vm.payments(stored) },
      onDismiss = { checking = null },
      onAccept = {
        vm.accept(stored.id)
        checking = null
      },
      onReject = {
        vm.dismiss(stored.id)
        checking = null
      },
    )
  }
  Scaffold(containerColor = CardListColors.page, topBar = { MoneyTopBar("Contracts") }) { padding ->
    val list = contracts ?: return@Scaffold Loading(Modifier.padding(padding))
    LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(bottom = MoneyCat.spacing.xl)) {
      val active = list.filter { c -> !c.parts.all { it.isEnded } }
      if (active.isNotEmpty()) {
        item(key = "summary", contentType = "summary") {
          SummaryCard(
            listOf(
              Stat("Out each month", Pence(active.filter { it.direction == Direction.OUT }.sumOf { monthlyCost(it).value })),
              Stat("In each month", Pence(active.filter { it.direction == Direction.IN }.sumOf { monthlyCost(it).value }), AmountTone.Income),
            ),
            modifier = Modifier.animateItem(),
            tone = CardTone.List,
          )
        }
      }
      if (suggestions.isNotEmpty()) {
        item(key = "s-title", contentType = "section") {
          SectionHeader(
            "${suggestions.size} ${if (suggestions.size == 1) "suggestion" else "suggestions"}",
            supporting = "Found in your payments. Is this an active contract?",
            modifier = Modifier.animateItem(),
          )
        }
        items(suggestions, key = { "s:${it.id.value}" }, contentType = { "suggestion" }) { stored ->
          SuggestionCard(
            stored,
            onAccept = { vm.accept(stored.id) },
            onDismiss = { vm.dismiss(stored.id) },
            onCheck = { checking = stored },
            modifier = Modifier.animateItem(),
          )
        }
      }
      if (list.isEmpty() && suggestions.isEmpty()) {
        item(key = "empty") {
          EmptyState("No contracts yet", "Accept a suggestion, or select transactions on the Transactions tab and create one.")
        }
      }
      for ((label, group) in byNextPayment(list, nextDates, today)) {
        item(key = "g:$label", contentType = "section") { SectionHeader(label, modifier = Modifier.animateItem()) }
        itemsIndexed(group, key = { _, c -> "c:${c.id.value}" }, contentType = { _, _ -> "contract" }) { i, contract ->
          ContractRow(
            contract,
            nextDates[contract.id.value],
            today,
            CardSlice(first = i == 0, last = i == group.lastIndex),
            Modifier.animateItem(),
          ) {
            onOpen(contract.id.value)
          }
        }
      }
    }
  }
}

private fun byNextPayment(list: List<Contract>, next: Map<Long, LocalDate>, today: LocalDate): List<Pair<String, List<Contract>>> {
  val weekEnd = today.plus(7, DateTimeUnit.DAY)
  val monthEnd = LocalDate(today.year, today.month, 1).plus(1, DateTimeUnit.MONTH)
  val (ended, active) = list.partition { c -> c.parts.all { it.isEnded } }
  val sorted = active.sortedWith(compareBy(nullsLast()) { next[it.id.value] })
  val sections = sorted.groupBy { c ->
    val date = next[c.id.value]
    when {
      date == null -> "Later"
      date <= weekEnd -> "Next 7 days"
      date < monthEnd -> "Rest of ${formatMonthName(today)}"
      else -> "Later"
    }
  }
  return listOf("Next 7 days", "Rest of ${formatMonthName(today)}", "Later").mapNotNull { label -> sections[label]?.let { label to it } } +
    listOfNotNull(ended.takeIf { it.isNotEmpty() }?.let { "Cancelled" to it })
}

@Composable
private fun SuggestionCard(stored: StoredSuggestion, onAccept: () -> Unit, onDismiss: () -> Unit, onCheck: () -> Unit, modifier: Modifier) {
  val suggestion = stored.suggestion
  val c = suggestion.contract
  val sign = if (c.direction == Direction.OUT) -1 else 1
  SectionCard(modifier, tone = CardTone.List) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Monogram(c.name, tone = if (c.direction == Direction.IN) Tone.Income else Tone.Pending)
      Column(Modifier.weight(1f).padding(horizontal = MoneyCat.spacing.m)) {
        Text(c.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        val single = c.parts.singleOrNull()
        Text(
          if (single != null) {
            "${intervalLabel(single)} · ${suggestion.basis.size} payments · last ${formatDay(single.schedule.anchor)}"
          } else {
            "${c.parts.size} parts · ${suggestion.basis.size} payments"
          },
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      if (c.parts.size == 1) Amount(Pence(sign * c.parts.single().currentAmount.value))
    }
    if (c.parts.size > 1) {
      Column(verticalArrangement = Arrangement.spacedBy(MoneyCat.spacing.xs)) {
        c.parts.forEach { part ->
          Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${part.label} · ${intervalLabel(part)}", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Amount(Pence(sign * part.currentAmount.value), style = MoneyCat.amounts.small)
          }
        }
      }
    }
    ActionButton("See payments", onCheck, Modifier.offset(x = -MoneyCat.spacing.m), kind = ActionKind.Text, icon = R.drawable.ic_list)
    Row(horizontalArrangement = Arrangement.spacedBy(MoneyCat.spacing.s)) {
      ActionButton("Dismiss", onDismiss, Modifier.weight(1f), kind = ActionKind.Outlined)
      ActionButton("Accept", onAccept, Modifier.weight(1f), icon = R.drawable.ic_check)
    }
  }
}

@Composable
private fun ContractRow(contract: Contract, next: LocalDate?, today: LocalDate, slice: CardSlice, modifier: Modifier, onClick: () -> Unit) {
  val ended = contract.parts.all { it.isEnded }
  val sign = if (contract.direction == Direction.OUT) -1 else 1
  val amount = contract.parts.lastOrNull()?.currentAmount ?: Pence.ZERO
  val monthly = monthlyCost(contract)
  val showMonthly = !ended && (monthly != amount || contract.parts.size > 1)
  val frequency = contract.parts.maxByOrNull { p -> paymentsPerYear(p).let { (n, d) -> n.toDouble() / d } }?.let(::intervalLabel)
  val due = next?.let(::formatDay)
  val supporting = if (ended) frequency else listOfNotNull(frequency, due).joinToString(" · ").ifEmpty { null }
  CompactRow(
    headline = contract.name,
    supporting = supporting,
    tags = if (ended || contract.isSalary) {
      {
        if (contract.isSalary) StatusChip("Salary", tone = Tone.Income, icon = R.drawable.ic_event)
        if (ended) StatusChip("Cancelled", tone = Tone.Neutral, icon = R.drawable.ic_block)
      }
    } else {
      null
    },
    leading = {
      Monogram(contract.name, tone = if (contract.direction == Direction.IN) Tone.Income else Tone.Secondary)
    },
    trailing = {
      Column(horizontalAlignment = Alignment.End) {
        Amount(Pence(sign * amount.value), tone = if (ended) AmountTone.Muted else AmountTone.Auto)
        if (showMonthly) {
          Text("${formatMoney(monthly)} a month", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
      }
    },
    slice = slice,
    modifier = modifier,
    onClick = onClick,
  )
}

package dev.marzahn.money_cat.feature.transactions

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.marzahn.money_cat.R
import dev.marzahn.money_cat.data.repo.TransactionView
import dev.marzahn.money_cat.data.sync.LONDON
import dev.marzahn.money_cat.logic.model.Pence
import dev.marzahn.money_cat.logic.model.TransactionId
import dev.marzahn.money_cat.ui.components.Amount
import dev.marzahn.money_cat.ui.components.AmountTone
import dev.marzahn.money_cat.ui.components.CompactRow
import dev.marzahn.money_cat.ui.components.DayHeader
import dev.marzahn.money_cat.ui.components.EmptyState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import dev.marzahn.money_cat.ui.components.CardListColors
import dev.marzahn.money_cat.ui.components.CardSlice
import dev.marzahn.money_cat.ui.components.ChoiceChip
import dev.marzahn.money_cat.ui.components.MenuChip
import dev.marzahn.money_cat.ui.components.PeriodDivider
import dev.marzahn.money_cat.ui.components.SearchField
import dev.marzahn.money_cat.ui.format.formatMonthName
import dev.marzahn.money_cat.ui.components.TagIcon
import dev.marzahn.money_cat.ui.components.Loading
import dev.marzahn.money_cat.ui.components.MainActionButton
import dev.marzahn.money_cat.ui.components.MoneyTopBar
import dev.marzahn.money_cat.ui.components.Monogram
import dev.marzahn.money_cat.ui.components.SectionHeader
import dev.marzahn.money_cat.ui.components.SelectedBadge
import dev.marzahn.money_cat.ui.components.StatusChip
import dev.marzahn.money_cat.ui.components.Tone
import dev.marzahn.money_cat.ui.format.formatDay
import dev.marzahn.money_cat.ui.format.formatDayWithYear
import dev.marzahn.money_cat.ui.format.relativeDay
import dev.marzahn.money_cat.ui.theme.MoneyCat
import kotlin.time.Clock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.todayIn
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun TransactionsScreen(onOpenContract: (Long) -> Unit, vm: TransactionsViewModel = koinViewModel()) {
  val booked by vm.booked.collectAsStateWithLifecycle()
  val pending by vm.pending.collectAsStateWithLifecycle()
  val categories by vm.categories.collectAsStateWithLifecycle()
  val contracts by vm.contractList.collectAsStateWithLifecycle()
  val contractOf by vm.contractOf.collectAsStateWithLifecycle()
  var selection by remember { mutableStateOf(emptySet<Long>()) }
  var open by remember { mutableStateOf<TransactionView?>(null) }
  val names = categories.associate { it.id to it.name }
  val today = remember { Clock.System.todayIn(LONDON) }
  val listState = rememberLazyListState()
  var query by rememberSaveable { mutableStateOf("") }
  var category by rememberSaveable { mutableStateOf<Long?>(null) }
  var moneyIn by rememberSaveable { mutableStateOf(false) }
  var inContract by rememberSaveable { mutableStateOf(false) }
  var toCheck by rememberSaveable { mutableStateOf(false) }
  val categoryOptions = remember(categories) { categories.map { CategoryOption(it.id, it.name) } + CategoryOption(UNCATEGORISED, "Uncategorised") }

  val fade = MoneyCat.motion.effects<Float>()
  val fastFade = MoneyCat.motion.fastEffects<Float>()
  val pop = MoneyCat.motion.fastSpatial<Float>()
  Scaffold(
    containerColor = CardListColors.page,
    topBar = {
      AnimatedContent(selection.isEmpty(), transitionSpec = { fadeIn(fade) togetherWith fadeOut(fastFade) }, label = "top bar") { browsing ->
        if (browsing) {
          MoneyTopBar("Transactions")
        } else {
          MoneyTopBar("${selection.size} selected", onClose = { selection = emptySet() })
        }
      }
    },
    floatingActionButton = {
      AnimatedVisibility(
        selection.isNotEmpty(),
        enter = scaleIn(pop, initialScale = 0.6f) + fadeIn(fade),
        exit = scaleOut(pop, targetScale = 0.6f) + fadeOut(fastFade),
      ) {
        MainActionButton("Create contract", R.drawable.ic_add, onClick = {
          vm.createContract(selection.toList(), onOpenContract)
          selection = emptySet()
        })
      }
    },
  ) { padding ->
    val list = booked ?: return@Scaffold Loading(Modifier.padding(padding))
    val filter = TxFilter(query.trim(), category, moneyIn, inContract, toCheck)
    val shownPending = remember(pending, filter) { pending.filter { filter.matchesPending(it.cleanedText, it.amountPence) } }
    val entries = remember(list, filter, contractOf) {
      txEntries(list.filter { filter.matches(it, it.row.id in contractOf) }, today)
    }
    val itemsBefore = 1 + (if (shownPending.isEmpty()) 0 else 1 + shownPending.size) + 1
    LazyColumn(
      Modifier.padding(padding).fillMaxSize(),
      state = listState,
      contentPadding = PaddingValues(bottom = if (selection.isEmpty()) MoneyCat.spacing.xl else MoneyCat.spacing.fabClearance),
    ) {
      item(key = "search", contentType = "search") {
        Column(Modifier.padding(top = MoneyCat.spacing.xs)) {
          SearchField(query, { query = it }, "Search transactions", Modifier.padding(horizontal = MoneyCat.spacing.gutter))
          Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = MoneyCat.spacing.gutter, vertical = MoneyCat.spacing.s),
            horizontalArrangement = Arrangement.spacedBy(MoneyCat.spacing.s),
          ) {
            MenuChip("Category", categoryOptions, categoryOptions.firstOrNull { it.id == category }, { it.name }, { category = it?.id })
            ChoiceChip("Money in", moneyIn, { moneyIn = !moneyIn })
            ChoiceChip("In a contract", inContract, { inContract = !inContract })
            ChoiceChip("To check", toCheck, { toCheck = !toCheck })
          }
        }
      }
      if (shownPending.isNotEmpty()) {
        item(key = "pending-title", contentType = "section") { SectionHeader("Pending", supporting = "Not booked by the bank yet") }
        itemsIndexed(shownPending, key = { _, p -> "p:${p.pendingKey}" }, contentType = { _, _ -> "pending" }) { i, p ->
          CompactRow(
            headline = p.cleanedText,
            supporting = formatDay(p.date),
            leading = { Monogram(p.cleanedText, tone = Tone.Pending) },
            trailing = { Amount(Pence(p.amountPence)) },
            slice = CardSlice(first = i == 0, last = i == shownPending.lastIndex),
          )
        }
      }
      when {
        list.isEmpty() -> item(key = "empty") {
          EmptyState("No transactions yet", "Connect Lloyds in Settings and the last 24 months arrive here.")
        }
        entries.isEmpty() -> item(key = "no-match") {
          EmptyState(
            "No matching transactions",
            "Try another search, or clear the filters.",
            actionLabel = "Clear filters",
            onAction = {
              query = ""
              category = null
              moneyIn = false
              inContract = false
              toCheck = false
            },
          )
        }
        else -> item(key = "booked-hint", contentType = "section") {
          SectionHeader("Booked", supporting = "Long-press to select several and create a contract")
        }
      }
      for ((i, entry) in entries.withIndex()) {
        when (entry) {
          is TxEntry.Month -> stickyHeader(key = entry.key, contentType = "month") { PeriodDivider(entry.title, rule = false) }
          is TxEntry.Header -> stickyHeader(key = entry.key, contentType = "day") {
            val day = entry.day
            val index = itemsBefore + i
            val stuck by remember(index) {
              derivedStateOf {
                val first = listState.firstVisibleItemIndex
                first > index || (first == index && listState.firstVisibleItemScrollOffset > 0)
              }
            }
            DayHeader(
              title = dayTitle(day.date, today),
              hint = if (today.daysUntil(day.date) in -1..0) formatDay(day.date) else null,
              dense = true,
              stuck = stuck,
              figure = if (day.transactions.size > 1) {
                { Amount(day.total, style = MoneyCat.amounts.small, tone = AmountTone.Muted) }
              } else {
                null
              },
            )
          }
          is TxEntry.Row -> item(key = entry.key, contentType = "tx") {
            val tx = entry.tx
            val row = tx.row
            val selected = row.id in selection
            val linked = row.id in contractOf
            CompactRow(
              headline = tx.displayName,
              supporting = row.categoryId?.let(names::get) ?: "Uncategorised",
              tags = if (linked || row.categoryNeedsReview) {
                {
                  if (linked) TagIcon(R.drawable.ic_autorenew, "In a contract")
                  if (row.categoryNeedsReview) StatusChip("Check", tone = Tone.Warning)
                }
              } else {
                null
              },
              leading = {
                if (selected) SelectedBadge() else Monogram(tx.displayName, tone = if (row.amountPence > 0) Tone.Income else Tone.Secondary)
              },
              trailing = { Amount(Pence(row.amountPence)) },
              slice = entry.slice,
              selected = selected,
              onClick = { if (selection.isEmpty()) open = tx else selection = selection.toggle(row.id) },
              onLongClick = { selection = selection.toggle(row.id) },
            )
          }
        }
      }
    }
  }

  open?.let { tx ->
    TransactionSheet(
      tx = tx,
      categories = categories,
      contracts = contracts,
      currentContract = contractOf[tx.row.id],
      onDismiss = { open = null },
      onCategory = { id, rule ->
        vm.setCategory(TransactionId(tx.row.id), id, rule)
        open = null
      },
      onRename = {
        vm.rename(TransactionId(tx.row.id), it)
        open = null
      },
      onLink = {
        vm.link(TransactionId(tx.row.id), it)
        open = null
      },
      onRemoveFromContract = {
        vm.removeFromContract(TransactionId(tx.row.id))
        open = null
      },
      onCreateContract = {
        vm.createContract(listOf(tx.row.id), onOpenContract)
        open = null
      },
      onOpenContract = {
        open = null
        onOpenContract(it)
      },
    )
  }
}

private data class Day(val date: LocalDate, val transactions: List<TransactionView>, val total: Pence)

private const val UNCATEGORISED = -1L

private data class CategoryOption(val id: Long, val name: String)

private data class TxFilter(
  val query: String,
  val category: Long?,
  val moneyIn: Boolean,
  val inContract: Boolean,
  val toCheck: Boolean,
) {
  fun matches(tx: TransactionView, linked: Boolean): Boolean {
    val row = tx.row
    return (textMatches(tx.displayName) || textMatches(row.cleanedText)) &&
      (!moneyIn || row.amountPence > 0) &&
      (category == null || (row.categoryId ?: UNCATEGORISED) == category) &&
      (!inContract || linked) &&
      (!toCheck || row.categoryNeedsReview)
  }

  fun matchesPending(text: String, amountPence: Long): Boolean =
    category == null && !inContract && !toCheck && textMatches(text) && (!moneyIn || amountPence > 0)

  private fun textMatches(text: String): Boolean = query.isEmpty() || text.contains(query, ignoreCase = true)
}

private sealed interface TxEntry {
  val key: String

  data class Month(val title: String, val month: LocalDate) : TxEntry {
    override val key = "m:${month.year}-${month.month}"
  }

  data class Header(val day: Day) : TxEntry {
    override val key = "d:${day.date}"
  }

  data class Row(val tx: TransactionView, val slice: CardSlice) : TxEntry {
    override val key = "t:${tx.row.id}"
  }
}

private fun txEntries(list: List<TransactionView>, today: LocalDate): List<TxEntry> {
  val raw = mutableListOf<TxEntry>()
  var month: Pair<Int, kotlinx.datetime.Month>? = null
  val placeholder = CardSlice(first = false, last = false)
  for ((date, txs) in list.groupBy { it.row.bookingDate }) {
    val m = date.year to date.month
    if (month != null && m != month) {
      raw += TxEntry.Month(formatMonthName(date) + if (date.year == today.year) "" else " ${date.year}", LocalDate(date.year, date.month, 1))
    }
    month = m
    raw += TxEntry.Header(Day(date, txs, Pence(txs.sumOf { it.row.amountPence })))
    txs.forEach { raw += TxEntry.Row(it, placeholder) }
  }
  return raw.mapIndexed { i, entry ->
    if (entry is TxEntry.Row) {
      entry.copy(slice = CardSlice(first = raw.getOrNull(i - 1) !is TxEntry.Row, last = raw.getOrNull(i + 1) !is TxEntry.Row))
    } else {
      entry
    }
  }
}

private fun dayTitle(date: LocalDate, today: LocalDate): String = when {
  today.daysUntil(date) in -1..0 -> relativeDay(date, today)
  date.year != today.year -> formatDayWithYear(date)
  else -> formatDay(date)
}

private fun Set<Long>.toggle(id: Long) = if (id in this) this - id else this + id

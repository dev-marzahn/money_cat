package dev.marzahn.money_cat.feature.forecast

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.marzahn.money_cat.R
import dev.marzahn.money_cat.data.repo.StaleState
import dev.marzahn.money_cat.data.sync.RefreshStatus
import dev.marzahn.money_cat.logic.forecast.ForecastDay
import dev.marzahn.money_cat.logic.forecast.ForecastRow
import dev.marzahn.money_cat.logic.forecast.LowBalanceWarning
import dev.marzahn.money_cat.logic.forecast.RowKind
import dev.marzahn.money_cat.logic.model.PartId
import dev.marzahn.money_cat.logic.model.Pence
import dev.marzahn.money_cat.logic.model.PlannedPayment
import dev.marzahn.money_cat.logic.model.TransactionId
import dev.marzahn.money_cat.ui.components.Banner
import dev.marzahn.money_cat.ui.components.BannerTone
import dev.marzahn.money_cat.ui.components.CardListColors
import dev.marzahn.money_cat.ui.components.CardSlice
import dev.marzahn.money_cat.ui.components.DayHeader
import dev.marzahn.money_cat.ui.components.EmptyState
import dev.marzahn.money_cat.ui.components.IconAction
import dev.marzahn.money_cat.ui.components.Loading
import dev.marzahn.money_cat.ui.components.MoneyDialog
import dev.marzahn.money_cat.ui.components.MoneyTopBar
import dev.marzahn.money_cat.ui.components.PeriodDivider
import dev.marzahn.money_cat.ui.components.StatusChip
import dev.marzahn.money_cat.ui.components.Tone
import dev.marzahn.money_cat.ui.format.formatDay
import dev.marzahn.money_cat.ui.format.formatMoney
import dev.marzahn.money_cat.ui.format.formatMonthName
import dev.marzahn.money_cat.ui.format.relativeDay
import dev.marzahn.money_cat.ui.theme.MoneyCat
import kotlin.time.Clock
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.plus
import org.koin.compose.viewmodel.koinViewModel

@Composable
private fun RefreshDialog(status: RefreshStatus, onDismiss: () -> Unit, onConfirm: () -> Unit) {
  val now = remember { Clock.System.now() }
  val updated = status.lastUpdated?.let { " Last updated ${refreshTime(it, now)}." }.orEmpty()
  val possibleFrom = status.possibleFrom
  if (possibleFrom != null) {
    MoneyDialog(
      "Refresh not possible yet",
      onDismiss,
      dismissLabel = "OK",
      text = (if (status.readsLeft == 0) "No bank reads left." else "Updated less than an hour ago.") +
        " You can refresh again ${refreshTime(possibleFrom, now)}.$updated",
    )
  } else {
    val reads = if (status.readsLeft == 1) "your last bank read" else "1 of your ${status.readsLeft} bank reads left"
    MoneyDialog(
      "Refresh from Lloyds?",
      onDismiss,
      confirmLabel = "Refresh",
      onConfirm = onConfirm,
      text = "This uses $reads for the next 24 hours. The app also refreshes by itself up to 3 times a day.$updated",
    )
  }
}

private sealed interface Plan {
  data object New : Plan

  data class Edit(val payment: PlannedPayment) : Plan
}

fun lowBalanceText(warning: LowBalanceWarning, today: LocalDate?): String {
  val start = if (today != null && warning.from <= today) "Your balance is below ${formatMoney(warning.threshold)} today"
  else "Your balance falls below ${formatMoney(warning.threshold)} on ${formatDay(warning.from)}" +
    (today?.let { " (${relativeDay(warning.from, it).lowercase()})" }.orEmpty())
  val lowest = if (warning.lowestDate == warning.from) "" else ", lowest ${formatMoney(warning.lowest)} on ${formatDay(warning.lowestDate)}"
  return "$start$lowest."
}

private const val INITIAL_MONTHS = 3

private const val MONTHS_PER_LOAD = 3

private const val LOAD_AHEAD_ITEMS = 10

private fun List<ForecastDay>.firstMonths(months: Int): List<ForecastDay> {
  val first = firstOrNull()?.date ?: return this
  val end = LocalDate(first.year, first.month, 1).plus(months, DateTimeUnit.MONTH)
  return takeWhile { it.date < end }
}

private sealed interface Entry {
  val key: String

  data class Header(val day: ForecastDay) : Entry {
    override val key = "day:${day.date}"
  }

  data class Row(val row: ForecastRow, val date: LocalDate, val slice: CardSlice = CardSlice(first = false, last = false)) : Entry {
    override val key = row.key
  }

  data class MonthStart(val closing: ForecastDay, val first: LocalDate) : Entry {
    override val key = "month:${first.year}-${first.month}"
  }
}

private fun entries(days: List<ForecastDay>): List<Entry> {
  val result = mutableListOf<Entry>()
  if (days.all { it.rows.isEmpty() }) return result
  var monthStart: Entry.MonthStart? = null
  for ((index, day) in days.withIndex()) {
    if (index > 0 && day.date.day == 1) monthStart = Entry.MonthStart(days[index - 1], day.date)
    if (day.rows.isEmpty()) continue
    monthStart?.let { result += it.copy(first = day.date) }
    monthStart = null
    result += Entry.Header(day)
    day.rows.sortedBy { if (it.kind == RowKind.OVERDUE) 0 else 1 }.forEach { result += Entry.Row(it, day.date) }
  }
  return result.mapIndexed { i, entry ->
    if (entry is Entry.Row) {
      entry.copy(slice = CardSlice(first = result.getOrNull(i - 1) !is Entry.Row, last = result.getOrNull(i + 1) !is Entry.Row))
    } else {
      entry
    }
  }
}

@Composable
fun ForecastScreen(onOpenSettings: () -> Unit, onOpenContract: (Long) -> Unit, vm: ForecastViewModel = koinViewModel()) {
  val forecast by vm.forecast.collectAsStateWithLifecycle()
  val stale by vm.stale.collectAsStateWithLifecycle()
  val threshold by vm.threshold.collectAsStateWithLifecycle()
  val refreshing by vm.refreshing.collectAsStateWithLifecycle()
  val message by vm.message.collectAsStateWithLifecycle()
  val snackbar = remember { SnackbarHostState() }
  var selected by remember { mutableStateOf<ForecastRow?>(null) }
  var editing by remember { mutableStateOf<ForecastRow?>(null) }
  var selectedDate by remember { mutableStateOf<LocalDate?>(null) }
  var linking by remember { mutableStateOf<PartId?>(null) }
  val planned by vm.planned.collectAsStateWithLifecycle()
  var planning by remember { mutableStateOf<Plan?>(null) }
  var confirmRefresh by remember { mutableStateOf<RefreshStatus?>(null) }
  val scope = rememberCoroutineScope()
  val listState = rememberLazyListState()
  var months by rememberSaveable { mutableIntStateOf(INITIAL_MONTHS) }

  LaunchedEffect(message) {
    message?.let {
      vm.messageShown()
      snackbar.showSnackbar(it)
    }
  }

  Scaffold(
    containerColor = CardListColors.page,
    topBar = {
      MoneyTopBar("Forecast", hero = true) {
        IconAction(R.drawable.ic_add, "Plan a payment", { planning = Plan.New })
        IconAction(R.drawable.ic_refresh, "Refresh from Lloyds", { scope.launch { confirmRefresh = vm.refreshStatus() } })
        IconAction(R.drawable.ic_settings, "Settings", onOpenSettings)
      }
    },
    snackbarHost = { SnackbarHost(snackbar) },
  ) { padding ->
    val current = forecast
    if (current == null) {
      Loading(Modifier.padding(padding))
      return@Scaffold
    }
    val shown = remember(current, months) { current.days.firstMonths(months) }
    val hasMore = shown.size < current.days.size
    val list = remember(shown) { entries(shown) }
    val nearEnd by remember {
      derivedStateOf {
        val info = listState.layoutInfo
        (info.visibleItemsInfo.lastOrNull()?.index ?: 0) >= info.totalItemsCount - LOAD_AHEAD_ITEMS
      }
    }
    LaunchedEffect(nearEnd, hasMore, months) { if (nearEnd && hasMore) months += MONTHS_PER_LOAD }
    val today = current.days.firstOrNull()
    val balanceNow = today?.let { Pence(it.endBalance.value - it.rows.sumOf { r -> r.amount.value }) } ?: Pence.ZERO
    val overdue = today?.rows?.count { it.kind == RowKind.OVERDUE } ?: 0
    val staleMessage = staleText(stale)
    val bannersFirst = current.lowBalance != null || staleMessage != null
    Box(Modifier.padding(padding).fillMaxSize()) {
      if (refreshing) LinearProgressIndicator(Modifier.fillMaxWidth().zIndex(1f))
      LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(bottom = MoneyCat.spacing.xl)) {
        item(key = "summary", contentType = "summary") { PaydayCard(current, threshold, balanceNow, overdue, overlap = bannersFirst) }
        current.lowBalance?.let { warning ->
          item(key = "low-balance") {
            Banner(
              text = lowBalanceText(warning, today?.date),
              tone = BannerTone.Warning,
              icon = R.drawable.ic_trending_down,
              title = "Low balance ahead",
            )
          }
        }
        staleMessage?.let { text ->
          item(key = "stale") {
            val reconnect = stale is StaleState.Reconnect
            Banner(
              text = text,
              tone = if (reconnect) BannerTone.Error else BannerTone.Warning,
              icon = if (reconnect) R.drawable.ic_warning else R.drawable.ic_cloud_off,
              actionLabel = if (reconnect) "Settings" else null,
              onAction = onOpenSettings,
            )
          }
        }
        if (list.isEmpty()) {
          item(key = "empty") {
            EmptyState(
              title = "Nothing scheduled yet",
              body = "Connect Lloyds in Settings, then accept the contracts Money Cat suggests.",
              actionLabel = "Open Settings",
              onAction = onOpenSettings,
            )
          }
        }
        if (bannersFirst && list.isNotEmpty()) item(key = "gap") { Spacer(Modifier.height(MoneyCat.spacing.s)) }
        val itemsBefore = 1 + listOfNotNull(current.lowBalance, staleMessage).size + if (bannersFirst && list.isNotEmpty()) 1 else 0
        for ((i, entry) in list.withIndex()) {
          when (entry) {
            is Entry.Header -> stickyHeader(key = entry.key, contentType = "header") {
              val date = entry.day.date
              val todayDate = today?.date ?: date
              val distance = todayDate.daysUntil(date)
              val index = itemsBefore + i
              val stuck by remember(index) {
                derivedStateOf {
                  val first = listState.firstVisibleItemIndex
                  first > index || (first == index && listState.firstVisibleItemScrollOffset > 0)
                }
              }
              DayHeader(
                stuck = stuck,
                title = if (distance <= 1) relativeDay(date, todayDate) else formatDay(date),
                hint = if (distance in 2..30) relativeDay(date, todayDate) else if (distance <= 1) formatDay(date) else null,
                balance = entry.day.endBalance,
                balanceLabel = if (entry.day == today) "Balance at end of day" else null,
                highlight = distance == 0,
                low = entry.day.belowThreshold,
                tag = if (date == current.summary.nextSalary) {
                  { StatusChip("Payday", tone = Tone.Income, icon = R.drawable.ic_event) }
                } else {
                  null
                },
              )
            }
            is Entry.Row -> item(key = entry.key, contentType = entry.row.kind) {
              ForecastRowItem(entry.row, entry.slice) {
                val plannedId = entry.row.provenance.plannedId
                if (plannedId != null) {
                  planned.firstOrNull { it.id == plannedId }?.let { planning = Plan.Edit(it) }
                } else {
                  selected = entry.row
                  selectedDate = entry.date
                }
              }
            }
            is Entry.MonthStart -> stickyHeader(key = entry.key, contentType = "month") {
              val sameYear = today == null || entry.first.year == today.date.year
              PeriodDivider(
                title = formatMonthName(entry.first) + if (sameYear) "" else " ${entry.first.year}",
                closingLabel = "${formatMonthName(entry.closing.date)} closes at",
                closingBalance = entry.closing.endBalance,
                rule = false,
              )
            }
          }
        }
      }
    }
  }

  selected?.let { row ->
    val partId = row.provenance.partId
    WhySheet(
      row = row,
      date = selectedDate,
      loadHistory = { partId?.let { vm.recentPayments(it) }.orEmpty() },
      onDismiss = { selected = null },
      onEditPayment = {
        editing = row
        selected = null
      },
      onSkip = {
        if (partId != null) row.provenance.nominalDate?.let { vm.skip(partId, it) }
        selected = null
      },
      onOpenContract = {
        row.provenance.contractId?.let { onOpenContract(it.value) }
        selected = null
      },
      onLink = {
        linking = partId
        selected = null
      },
    )
  }
  editing?.let { row ->
    val partId = row.provenance.partId
    val nominal = row.provenance.nominalDate
    if (partId != null && nominal != null) {
      OccurrenceEditorSheet(
        name = row.label,
        date = selectedDate ?: nominal,
        amount = row.amount,
        onDismiss = { editing = null },
        onSave = { date, amount ->
          vm.editPayment(partId, nominal, date, amount)
          editing = null
        },
        onDelete = {
          vm.skip(partId, nominal)
          editing = null
        },
      )
    }
  }
  confirmRefresh?.let { status ->
    RefreshDialog(
      status,
      onDismiss = { confirmRefresh = null },
      onConfirm = {
        vm.refresh()
        confirmRefresh = null
      },
    )
  }
  planning?.let { plan ->
    val existing = (plan as? Plan.Edit)?.payment
    PlannedPaymentSheet(
      existing = existing,
      onDismiss = { planning = null },
      onSave = { name, date, amount ->
        vm.savePlanned(name, date, amount, existing?.id)
        planning = null
      },
      onDelete = {
        existing?.let { vm.deletePlanned(it.id) }
        planning = null
      },
    )
  }
  linking?.let { partId ->
    LinkTransactionSheet(
      load = { vm.linkCandidates(partId) },
      onDismiss = { linking = null },
      onPick = {
        vm.link(TransactionId(it.id), partId)
        linking = null
      },
    )
  }
}

package dev.marzahn.money_cat.feature.forecast

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.marzahn.money_cat.data.db.BankTransactionEntity
import dev.marzahn.money_cat.data.db.LinkedTransactionRow
import dev.marzahn.money_cat.data.db.SyncTrigger
import dev.marzahn.money_cat.data.repo.ContractRepository
import dev.marzahn.money_cat.data.repo.ForecastRepository
import dev.marzahn.money_cat.data.repo.ForecastSettings
import dev.marzahn.money_cat.data.repo.PlannedPaymentRepository
import dev.marzahn.money_cat.data.repo.StaleState
import dev.marzahn.money_cat.data.repo.TransactionRepository
import dev.marzahn.money_cat.data.sync.LONDON
import dev.marzahn.money_cat.data.sync.RefreshStatus
import dev.marzahn.money_cat.data.sync.SkipReason
import dev.marzahn.money_cat.data.sync.SyncOutcome
import dev.marzahn.money_cat.data.sync.SyncService
import dev.marzahn.money_cat.logic.forecast.Forecast
import dev.marzahn.money_cat.logic.model.PartId
import dev.marzahn.money_cat.logic.model.Pence
import dev.marzahn.money_cat.logic.model.PlannedId
import dev.marzahn.money_cat.logic.model.PlannedPayment
import dev.marzahn.money_cat.logic.model.TransactionId
import dev.marzahn.money_cat.sync.SyncScheduler
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import dev.marzahn.money_cat.ui.format.formatDay
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.todayIn

class ForecastViewModel(
  forecasts: ForecastRepository,
  private val sync: SyncService,
  private val contracts: ContractRepository,
  private val transactions: TransactionRepository,
  private val scheduler: SyncScheduler,
  private val plannedPayments: PlannedPaymentRepository,
  forecastSettings: ForecastSettings,
) : ViewModel() {
  val forecast: StateFlow<Forecast?> = forecasts.observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

  val threshold: StateFlow<Pence> = forecastSettings.lowBalanceThreshold.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Pence.ZERO)
  val planned: StateFlow<List<PlannedPayment>> =
    plannedPayments.observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
  val stale: StateFlow<StaleState?> = forecasts.stale().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

  private val _refreshing = MutableStateFlow(false)
  val refreshing = _refreshing.asStateFlow()

  private val _message = MutableStateFlow<String?>(null)
  val message = _message.asStateFlow()

  fun refresh() {
    if (_refreshing.value) return
    viewModelScope.launch {
      _refreshing.value = true
      val outcome = sync.sync(SyncTrigger.MANUAL)
      _refreshing.value = false
      _message.value = refreshMessage(outcome)
      if (outcome is SyncOutcome.Success) scheduler.categoriseNow()
    }
  }

  suspend fun refreshStatus(): RefreshStatus = sync.refreshStatus()

  fun messageShown() {
    _message.value = null
  }

  suspend fun recentPayments(partId: PartId): List<LinkedTransactionRow> = contracts.recentPayments(partId)

  suspend fun linkCandidates(partId: PartId): List<BankTransactionEntity> =
    transactions.linkCandidates(partId, Clock.System.todayIn(LONDON))

  fun link(transactionId: TransactionId, partId: PartId) = viewModelScope.launch { contracts.link(transactionId, partId) }

  fun skip(partId: PartId, nominalDate: LocalDate) = viewModelScope.launch { contracts.skipOccurrence(partId, nominalDate) }

  fun editPayment(partId: PartId, nominalDate: LocalDate, newDate: LocalDate?, newAmount: Pence?) =
    viewModelScope.launch { contracts.overrideOccurrence(partId, nominalDate, newDate, newAmount) }

  fun savePlanned(name: String, date: LocalDate, amount: Pence, id: PlannedId?) =
    viewModelScope.launch { plannedPayments.save(name, date, amount, id) }

  fun deletePlanned(id: PlannedId) = viewModelScope.launch { plannedPayments.delete(id) }
}

fun refreshTime(instant: Instant, now: Instant, zone: TimeZone = LONDON): String {
  val clock = clockTime(instant, zone)
  return when (now.toLocalDateTime(zone).date.daysUntil(instant.toLocalDateTime(zone).date)) {
    0 -> "at $clock"
    1 -> "tomorrow at $clock"
    -1 -> "yesterday at $clock"
    else -> "on ${formatDay(instant.toLocalDateTime(zone).date)} at $clock"
  }
}

private fun clockTime(instant: Instant, zone: TimeZone = LONDON): String {
  val t = instant.toLocalDateTime(zone)
  return "${t.hour.toString().padStart(2, '0')}:${t.minute.toString().padStart(2, '0')}"
}

fun refreshMessage(outcome: SyncOutcome): String = when (outcome) {
  is SyncOutcome.Success -> if (outcome.newCount == 0) "Up to date" else "${outcome.newCount} new transactions"
  is SyncOutcome.Skipped -> when (outcome.reason) {
    SkipReason.NO_ACCOUNT -> "Connect Lloyds in Settings first"
    SkipReason.DAILY_BUDGET -> "Bank refresh limit reached"
    SkipReason.DEMO -> "Demo data: there is no bank to refresh"
    SkipReason.RECENTLY_UPDATED ->
      "Up to date: updated less than an hour ago" + outcome.until?.let { ". Refresh again from ${clockTime(it)}" }.orEmpty()
  }
  is SyncOutcome.Failed -> "Couldn't refresh: ${outcome.errorType.name.lowercase().replace('_', ' ')}"
}

fun staleText(state: StaleState?, now: Instant = Clock.System.now(), zone: TimeZone = LONDON): String? {
  val today = now.toLocalDateTime(zone).date
  fun time(instant: Instant): String {
    val t = instant.toLocalDateTime(zone)
    val clock = clockTime(instant, zone)
    return when (today.daysUntil(t.date)) {
      0 -> clock
      1 -> "tomorrow at $clock"
      -1 -> "yesterday at $clock"
      else -> "${formatDay(t.date)} at $clock"
    }
  }
  val updated = state?.lastSuccessAt?.let { " Last updated ${time(it)}." }.orEmpty()
  return when (state) {
    null, is StaleState.None -> null
    is StaleState.NetworkError -> "Couldn't reach the bank.$updated"
    is StaleState.LimitReached -> "Bank refresh limit reached, next update ${time(state.nextAt).let { if (it[0].isDigit()) "at $it" else it }}.$updated"
    is StaleState.Reconnect -> "Reconnect Lloyds.$updated"
    is StaleState.Old -> if (state.lastSuccessAt == null) "Not synced yet." else "Data may be out of date.$updated"
  }
}

package dev.marzahn.money_cat.data.sync

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.marzahn.money_cat.data.bank.BankDataSource
import dev.marzahn.money_cat.data.bank.BankResult
import dev.marzahn.money_cat.data.bank.LLOYDS_INSTITUTION_ID
import dev.marzahn.money_cat.data.bank.ConnectionResult
import dev.marzahn.money_cat.data.bank.RemoteAccount
import dev.marzahn.money_cat.data.bank.map
import dev.marzahn.money_cat.data.db.AccountEntity
import dev.marzahn.money_cat.data.db.MoneyCatDatabase
import dev.marzahn.money_cat.data.db.SyncRunEntity
import dev.marzahn.money_cat.data.db.SyncRunOutcome
import dev.marzahn.money_cat.data.db.SyncTrigger
import kotlin.random.Random
import kotlin.time.Clock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first

const val APP_REDIRECT = "moneycat://callback"

sealed interface ConnectionState {
  data object Idle : ConnectionState

  data class AwaitingRedirect(val link: String) : ConnectionState

  data class ChooseAccount(val accounts: List<RemoteAccount>) : ConnectionState

  data object Connected : ConnectionState

  data class Failed(val result: BankResult<*>) : ConnectionState
}

class ConnectionService(
  private val bank: BankDataSource,
  private val db: MoneyCatDatabase,
  private val prefs: DataStore<Preferences>,
  private val sync: SyncService,
  private val clock: Clock,
) {
  private val _state = MutableStateFlow<ConnectionState>(ConnectionState.Idle)
  val state: StateFlow<ConnectionState> = _state.asStateFlow()

  private var completed: ConnectionResult? = null

  suspend fun start(institutionId: String = LLOYDS_INSTITUTION_ID, redirect: String = APP_REDIRECT): BankResult<String> {
    val institution = when (val result = bank.institution(institutionId)) {
      is BankResult.Ok -> result.value
      else -> return result.map { error("unreachable") }.also { _state.value = ConnectionState.Failed(result) }
    }
    val reference = randomReference()
    return when (val result = bank.startConnection(institution, redirect, reference)) {
      is BankResult.Ok -> {
        prefs.edit {
          it[REQUISITION_ID] = result.value.requisitionId
          it[REFERENCE] = reference
          it[AGREEMENT_ID] = result.value.agreementId
          it[ACCESS_DAYS] = result.value.accessValidForDays
        }
        _state.value = ConnectionState.AwaitingRedirect(result.value.link)
        BankResult.Ok(result.value.link)
      }
      else -> result.map { error("unreachable") }.also { _state.value = ConnectionState.Failed(result) }
    }
  }

  suspend fun complete(ref: String?): BankResult<List<RemoteAccount>>? {
    val saved = prefs.data.first()
    if (ref == null || ref != saved[REFERENCE]) return null
    val requisitionId = saved[REQUISITION_ID] ?: return null
    val now = clock.now()
    var detailsCalls = 0
    val result = bank.completeConnection(requisitionId, saved[AGREEMENT_ID].orEmpty(), saved[ACCESS_DAYS] ?: 90) { detailsCalls++ }
    db.syncRunDao().insert(
      SyncRunEntity(
        startedAt = now,
        finishedAt = clock.now(),
        trigger = SyncTrigger.CONNECT,
        outcome = if (result is BankResult.Ok) SyncRunOutcome.SUCCESS else SyncRunOutcome.FAILED,
        errorType = if (result is BankResult.Ok) null else errorTypeOf(result),
        detailsCalls = detailsCalls,
      ),
    )
    if (result !is BankResult.Ok) {
      _state.value = ConnectionState.Failed(result)
      return result.map { error("unreachable") }
    }
    completed = result.value
    _state.value = ConnectionState.ChooseAccount(result.value.accounts)
    return BankResult.Ok(result.value.accounts)
  }

  suspend fun choose(account: RemoteAccount): SyncOutcome {
    val result = checkNotNull(completed) { "complete() first" }
    val saved = prefs.data.first()
    val existing = if (account.sortCode != null && account.accountNumber != null) {
      db.accountDao().findBySortCodeAndNumber(account.sortCode, account.accountNumber)
    } else {
      db.accountDao().current()
    }
    val row = AccountEntity(
      id = existing?.id ?: 0,
      displayName = account.displayName,
      sortCode = account.sortCode,
      accountNumber = account.accountNumber,
      providerAccountId = account.providerAccountId,
      agreementId = result.agreementId,
      requisitionId = saved[REQUISITION_ID].orEmpty(),
      accessExpiresAt = result.accessExpiresAt,
      cashAccountType = account.cashAccountType,
      currency = account.currency,
    )
    if (existing == null) db.accountDao().insert(row) else db.accountDao().upsert(row)
    prefs.edit {
      it.remove(REQUISITION_ID)
      it.remove(REFERENCE)
      it.remove(AGREEMENT_ID)
      it.remove(ACCESS_DAYS)
    }
    completed = null
    _state.value = ConnectionState.Connected
    return sync.sync(if (existing == null) SyncTrigger.FIRST else SyncTrigger.MANUAL)
  }

  private fun randomReference(): String = Random.nextBytes(16).joinToString("") { (it.toInt() and 0xff).toString(16).padStart(2, '0') }

  private companion object {
    val REQUISITION_ID = stringPreferencesKey("connect_requisition_id")
    val REFERENCE = stringPreferencesKey("connect_reference")
    val AGREEMENT_ID = stringPreferencesKey("connect_agreement_id")
    val ACCESS_DAYS = intPreferencesKey("connect_access_days")
  }
}

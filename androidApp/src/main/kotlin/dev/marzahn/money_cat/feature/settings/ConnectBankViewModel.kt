package dev.marzahn.money_cat.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.marzahn.money_cat.SIGN_IN_LINK
import dev.marzahn.money_cat.data.bank.BankResult
import dev.marzahn.money_cat.data.bank.LLOYDS_INSTITUTION_ID
import dev.marzahn.money_cat.data.bank.RemoteAccount
import dev.marzahn.money_cat.data.sync.ConnectionService
import dev.marzahn.money_cat.data.sync.ConnectionState
import dev.marzahn.money_cat.sync.SyncScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch

class ConnectBankViewModel(
  private val connection: ConnectionService,
  private val scheduler: SyncScheduler,
  private val appScope: CoroutineScope,
) : ViewModel() {
  val state: StateFlow<ConnectionState> = connection.state

  private val _links = MutableSharedFlow<String>(extraBufferCapacity = 1)

  val links = _links.asSharedFlow()

  fun connect(institution: String = LLOYDS_INSTITUTION_ID) = viewModelScope.launch {
    val result = connection.start(institution, SIGN_IN_LINK)
    if (result is BankResult.Ok) _links.emit(result.value)
  }

  fun choose(account: RemoteAccount) = appScope.launch {
    connection.choose(account)
    scheduler.schedule()
    scheduler.categoriseNow()
  }
}

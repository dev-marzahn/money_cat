package dev.marzahn.money_cat.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.marzahn.money_cat.data.ai.JevClient
import dev.marzahn.money_cat.data.bank.BankResult
import dev.marzahn.money_cat.data.bank.GoCardlessClient
import dev.marzahn.money_cat.data.db.AccountEntity
import dev.marzahn.money_cat.data.db.CategoryEntity
import dev.marzahn.money_cat.data.db.CategoryRuleEntity
import dev.marzahn.money_cat.data.db.MerchantRuleEntity
import dev.marzahn.money_cat.data.db.MoneyCatDatabase
import dev.marzahn.money_cat.data.db.SyncRunEntity
import dev.marzahn.money_cat.data.repo.CategoryRepository
import dev.marzahn.money_cat.data.repo.ForecastSettings
import dev.marzahn.money_cat.logic.model.Pence
import dev.marzahn.money_cat.data.secrets.SecretName
import dev.marzahn.money_cat.data.secrets.SecretStatus
import dev.marzahn.money_cat.data.secrets.SecretStore
import dev.marzahn.money_cat.dev.DeveloperTools
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class KeyState(val name: SecretName, val status: SecretStatus, val last4: String?)

val EDITABLE_KEYS = listOf(SecretName.GOCARDLESS_SECRET_ID, SecretName.GOCARDLESS_SECRET_KEY, SecretName.JEV_API_KEY)

class SettingsViewModel(
  private val secrets: SecretStore,
  private val goCardless: GoCardlessClient,
  private val jev: JevClient,
  db: MoneyCatDatabase,
  private val categoryRepository: CategoryRepository,
  developerTools: DeveloperTools?,
  private val forecastSettings: ForecastSettings,
) : ViewModel() {
  private fun <T> Flow<T>.state(initial: T) = stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)

  val lowBalanceThreshold: StateFlow<Pence> = forecastSettings.lowBalanceThreshold.state(Pence.ZERO)

  fun setLowBalanceThreshold(threshold: Pence) = viewModelScope.launch { forecastSettings.setLowBalanceThreshold(threshold) }

  private val refresh = MutableStateFlow(0)

  val keys: StateFlow<List<KeyState>> = combine(
    EDITABLE_KEYS.map { name -> secrets.status(name).map { name to it } } + refresh.map { null },
  ) { pairs ->
    pairs.filterNotNull().map { (name, status) -> KeyState(name, status, secrets.get(name)?.takeLast(4)) }
  }.state(emptyList())

  val account: StateFlow<AccountEntity?> = db.accountDao().observeCurrent().state(null)
  val syncLog: StateFlow<List<SyncRunEntity>> = db.syncRunDao().observeRecent(50).state(emptyList())
  val categories: StateFlow<List<CategoryEntity>> = categoryRepository.categories().state(emptyList())
  val categoryRules: StateFlow<List<CategoryRuleEntity>> = categoryRepository.categoryRules().state(emptyList())
  val merchantRules: StateFlow<List<MerchantRuleEntity>> = categoryRepository.merchantRules().state(emptyList())

  private val _message = MutableStateFlow<String?>(null)
  val message = _message.asStateFlow()

  fun messageShown() {
    _message.value = null
  }

  fun setKey(name: SecretName, value: String) = viewModelScope.launch {
    secrets.set(name, value.trim())
    if (name != SecretName.JEV_API_KEY) secrets.clear(SecretName.GOCARDLESS_TOKENS)
    refresh.value++
  }

  fun test(name: SecretName) = viewModelScope.launch {
    _message.value = if (name == SecretName.JEV_API_KEY) {
      val answer = jev.yesNo("Is this a test?", "This is a test message from Money Cat's settings.")
      if (answer == null) "Jev didn't answer: check the key" else "Jev works"
    } else {
      secrets.clear(SecretName.GOCARDLESS_TOKENS)
      when (val result = goCardless.testCredentials()) {
        is BankResult.Ok -> "GoCardless keys work"
        BankResult.Unauthorized -> "GoCardless rejected the keys"
        else -> "Couldn't test the keys: $result"
      }
    }
  }

  val loadDemoData: (() -> Unit)? = developerTools?.let { tools ->
    {
      viewModelScope.launch {
        tools.loadDemoData()
        _message.value = "Demo data loaded"
      }
    }
  }

  fun addCategory(name: String) = viewModelScope.launch { categoryRepository.add(name.trim()) }

  fun renameCategory(id: Long, name: String) = viewModelScope.launch { categoryRepository.rename(id, name.trim()) }

  fun deleteCategory(id: Long) = viewModelScope.launch {
    if (!categoryRepository.delete(id)) _message.value = "In use: it can only be renamed"
  }

  fun deleteCategoryRule(id: Long) = viewModelScope.launch { categoryRepository.deleteCategoryRule(id) }

  fun deleteMerchantRule(id: Long) = viewModelScope.launch { categoryRepository.deleteMerchantRule(id) }
}

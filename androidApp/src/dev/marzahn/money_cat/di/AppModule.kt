package dev.marzahn.money_cat.di

import dev.marzahn.money_cat.AppStart
import dev.marzahn.money_cat.feature.budgets.BudgetsViewModel
import dev.marzahn.money_cat.feature.contracts.ContractDetailViewModel
import dev.marzahn.money_cat.feature.contracts.ContractsViewModel
import dev.marzahn.money_cat.feature.forecast.ForecastViewModel
import dev.marzahn.money_cat.feature.settings.ConnectBankViewModel
import dev.marzahn.money_cat.feature.settings.SettingsViewModel
import dev.marzahn.money_cat.feature.transactions.TransactionsViewModel
import dev.marzahn.money_cat.notify.Notifications
import dev.marzahn.money_cat.signInLink
import dev.marzahn.money_cat.sync.SyncScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.module

const val APP_SCOPE = "app"

val appModule = module {
  single(named(APP_SCOPE)) { CoroutineScope(SupervisorJob() + Dispatchers.Default) }
  single { SyncScheduler(androidContext()) }
  single { scheduleSyncOnStart(get()) }
  single { Notifications(androidContext(), get()) }
  viewModel { ForecastViewModel(get(), get(), get(), get(), get(), get(), get()) }
  viewModel { TransactionsViewModel(get(), get(), get()) }
  viewModel { ContractsViewModel(get(), get(), get()) }
  viewModel { params -> ContractDetailViewModel(params.get(), get(), get(), get(), get()) }
  viewModel { BudgetsViewModel(get(), get()) }
  viewModel {
    SettingsViewModel(
      secrets = get(),
      goCardless = get(),
      jev = get(),
      db = get(),
      categoryRepository = get(),
      developerTools = getOrNull(),
      forecastSettings = get(),
    )
  }
  viewModel { ConnectBankViewModel(get(), get(), get(named(APP_SCOPE)), androidContext().signInLink()) }
}

private fun scheduleSyncOnStart(scheduler: SyncScheduler) = AppStart { account ->
  if (account != null) scheduler.schedule()
}

package dev.marzahn.money_cat.data.di

import androidx.room.RoomDatabase
import dev.marzahn.money_cat.data.ai.Categoriser
import dev.marzahn.money_cat.data.ai.HttpJevClient
import dev.marzahn.money_cat.data.ai.JevClient
import dev.marzahn.money_cat.data.ai.MatchResolver
import dev.marzahn.money_cat.data.bank.BankDataSource
import dev.marzahn.money_cat.data.bank.GoCardlessBankDataSource
import dev.marzahn.money_cat.data.bank.GoCardlessClient
import dev.marzahn.money_cat.data.db.MoneyCatDatabase
import dev.marzahn.money_cat.data.repo.BudgetRepository
import dev.marzahn.money_cat.data.repo.CategoryRepository
import dev.marzahn.money_cat.data.repo.ContractRepository
import dev.marzahn.money_cat.data.repo.ForecastRepository
import dev.marzahn.money_cat.data.repo.ForecastSettings
import dev.marzahn.money_cat.data.repo.PlannedPaymentRepository
import dev.marzahn.money_cat.data.repo.SuggestionStore
import dev.marzahn.money_cat.data.repo.TransactionRepository
import dev.marzahn.money_cat.data.sync.ConnectionService
import dev.marzahn.money_cat.data.sync.SyncService
import dev.marzahn.money_cat.logic.calendar.HolidayCalendar
import io.ktor.client.HttpClientConfig
import kotlin.time.Clock
import org.koin.dsl.module

class HttpExtraConfig(val apply: HttpClientConfig<*>.() -> Unit)

val dataModule = module {
  single<Clock> { Clock.System }
  single { HolidayCalendar() }
  single<MoneyCatDatabase> { get<RoomDatabase.Builder<MoneyCatDatabase>>().build() }
  single { GoCardlessClient(get(), get(), get(), getOrNull<HttpExtraConfig>()?.apply ?: {}) }
  single<BankDataSource> { GoCardlessBankDataSource(get(), get()) }
  single<JevClient> { HttpJevClient(get(), get(), getOrNull<HttpExtraConfig>()?.apply ?: {}) }
  single { Categoriser(get(), get(), get()) }
  single { MatchResolver(get(), get(), get()) }
  single { BudgetRepository(get(), get()) }
  single { CategoryRepository(get()) }
  single { SuggestionStore(get()) }
  single { SyncService(get(), get(), get(), get(), get(), get()) }
  single { ConnectionService(get(), get(), get(), get(), get()) }
  single { ContractRepository(get(), get(), get(), get()) }
  single { TransactionRepository(get()) }
  single { ForecastSettings(get()) }
  single { PlannedPaymentRepository(get()) }
  single { ForecastRepository(get(), get(), get(), get(), get<ForecastSettings>().lowBalanceThreshold) }
}

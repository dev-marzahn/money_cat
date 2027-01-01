package dev.marzahn.money_cat.data.repo

import dev.marzahn.money_cat.data.ai.Categoriser
import dev.marzahn.money_cat.data.db.BalanceEntity
import dev.marzahn.money_cat.data.db.MoneyCatDatabase
import dev.marzahn.money_cat.data.db.SyncRunOutcome
import dev.marzahn.money_cat.data.db.SyncTrigger
import dev.marzahn.money_cat.data.db.toBooked
import dev.marzahn.money_cat.data.db.toContracts
import dev.marzahn.money_cat.data.db.toOverride
import dev.marzahn.money_cat.data.db.toPending
import dev.marzahn.money_cat.data.sync.LONDON
import dev.marzahn.money_cat.data.sync.budgetResetAt
import dev.marzahn.money_cat.logic.calendar.HolidayCalendar
import dev.marzahn.money_cat.logic.forecast.Forecast
import dev.marzahn.money_cat.logic.forecast.ForecastInput
import dev.marzahn.money_cat.logic.forecast.forecast
import dev.marzahn.money_cat.logic.model.Budget
import dev.marzahn.money_cat.logic.model.BudgetId
import dev.marzahn.money_cat.logic.model.CategoryId
import dev.marzahn.money_cat.logic.model.Direction
import dev.marzahn.money_cat.logic.model.PartId
import dev.marzahn.money_cat.logic.model.Pence
import dev.marzahn.money_cat.logic.model.PlannedPayment
import kotlin.time.Clock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn

val START_BALANCE_TYPES = listOf(
  "interimBooked" to false,
  "closingBooked" to false,
  "interimAvailable" to true,
  "expected" to true,
)

class ForecastRepository(
  private val db: MoneyCatDatabase,
  private val clock: Clock,
  private val calendar: HolidayCalendar,
  private val categoriser: Categoriser,
  private val lowBalanceThreshold: Flow<Pence> = flowOf(Pence.ZERO),
) {
  fun today(): Flow<LocalDate> = flow {
    while (true) {
      val today = clock.todayIn(LONDON)
      emit(today)
      val next = today.plus(1, DateTimeUnit.DAY).atStartOfDayIn(LONDON)
      delay(next - clock.now())
    }
  }.distinctUntilChanged()

  fun observe(): Flow<Forecast> = shared

  private val shared: Flow<Forecast> by lazy {
    calculate().shareIn(CoroutineScope(SupervisorJob() + Dispatchers.Default), SharingStarted.WhileSubscribed(5_000), replay = 1)
  }

  private fun calculate(): Flow<Forecast> {
    val contracts = combine(
      db.contractDao().observeContracts(),
      db.contractDao().observeParts(),
      db.contractDao().observeAmountChanges(),
      ::toContracts,
    )
    val bank = combine(
      db.accountDao().observeBalances(),
      db.transactionDao().observePending(),
      db.transactionDao().observeBooked(),
      db.linkDao().observeLinked(),
      db.contractDao().observeOverrides(),
    ) { balances, pending, booked, links, overrides -> BankSnapshot(balances, pending, booked, links, overrides) }
    val categories = combine(
      db.budgetDao().observeBudgets(),
      db.categoryDao().observeCategories(),
      db.categoryDao().observeCategoryRules(),
      db.categoryDao().observeGuesses(),
    ) { budgets, cats, rules, guesses -> CategorySnapshot(budgets, cats, rules, guesses) }
    val user = combine(db.plannedPaymentDao().observe(), lowBalanceThreshold) { planned, threshold ->
      UserSnapshot(planned.map { it.toPlanned() }, threshold)
    }
    return combine(today(), contracts, bank, categories, user) { today, c, b, cat, u -> build(today, c, b, cat, u) }
      .flowOn(Dispatchers.Default)
  }

  suspend fun once(): Forecast = calculate().first()

  fun stale(): Flow<StaleState> = combine(
    db.syncRunDao().observeRecent(),
    db.accountDao().observeCurrent(),
    today(),
  ) { runs, account, _ ->
    StaleState.of(
      latest = runs.firstOrNull { it.trigger != SyncTrigger.CONNECT && it.trigger != SyncTrigger.RAW },
      lastSuccessAt = runs.firstOrNull { it.outcome == SyncRunOutcome.SUCCESS && it.balancesCalls > 0 }?.finishedAt,
      accessExpiresAt = account?.accessExpiresAt,
      now = clock.now(),
      nextBudgetReset = budgetResetAt(runs, clock.now()),
    )
  }

  private fun build(
    today: LocalDate,
    contracts: List<dev.marzahn.money_cat.logic.model.Contract>,
    bank: BankSnapshot,
    categories: CategorySnapshot,
    user: UserSnapshot,
  ): Forecast {
    val (balance, includesPending) = startBalance(bank.balances)
    val linkedIds = bank.links.map { it.transactionId }.toSet()
    val monthStart = LocalDate(today.year, today.month, 1)
    val spending = bank.booked
      .filter { it.bookingDate >= monthStart && it.bookingDate <= today && it.id !in linkedIds && it.categoryId != null }
      .groupBy { CategoryId(it.categoryId!!) }
      .mapValues { (_, rows) -> Pence(-rows.sumOf { it.amountPence }) }
    val pending = bank.pending.map { it.toPending() }
    val pendingCategories = bank.pending.mapNotNull { row ->
      val direction = if (row.amountPence < 0) Direction.OUT else Direction.IN
      categoriser.categoryForPending(row.cleanedText, direction, categories.rules, categories.guesses)
        ?.let { row.pendingKey to CategoryId(it) }
    }.toMap()
    return forecast(
      ForecastInput(
        today = today,
        startBalance = balance,
        balanceIncludesPending = includesPending,
        pending = pending,
        pendingCategories = pendingCategories,
        contracts = contracts,
        overrides = bank.overrides.map { it.toOverride() },
        linked = bank.links.groupBy({ PartId(it.partId) }, { it.toBooked() }),
        budgets = categories.budgets.map { Budget(BudgetId(it.id), CategoryId(it.categoryId), Pence(it.monthlyAmountPence)) },
        categoryNames = categories.categories.associate { CategoryId(it.id) to it.name },
        bookedSpending = spending,
        calendar = calendar,
        planned = user.planned,
        lowBalanceThreshold = user.threshold,
      ),
    )
  }

  private data class UserSnapshot(val planned: List<PlannedPayment>, val threshold: Pence)

  private data class BankSnapshot(
    val balances: List<BalanceEntity>,
    val pending: List<dev.marzahn.money_cat.data.db.PendingTransactionEntity>,
    val booked: List<dev.marzahn.money_cat.data.db.BankTransactionEntity>,
    val links: List<dev.marzahn.money_cat.data.db.LinkedTransactionRow>,
    val overrides: List<dev.marzahn.money_cat.data.db.OccurrenceOverrideEntity>,
  )

  private data class CategorySnapshot(
    val budgets: List<dev.marzahn.money_cat.data.db.BudgetEntity>,
    val categories: List<dev.marzahn.money_cat.data.db.CategoryEntity>,
    val rules: List<dev.marzahn.money_cat.data.db.CategoryRuleEntity>,
    val guesses: List<dev.marzahn.money_cat.data.db.CategoryGuessEntity>,
  )

  companion object {
    fun startBalance(balances: List<BalanceEntity>): Pair<Pence, Boolean> {
      for ((type, includesPending) in START_BALANCE_TYPES) {
        balances.firstOrNull { it.type == type }?.let { return Pence(it.amountPence) to includesPending }
      }
      return (balances.firstOrNull()?.let { Pence(it.amountPence) } ?: Pence.ZERO) to false
    }
  }
}

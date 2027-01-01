package dev.marzahn.money_cat.data.repo

import dev.marzahn.money_cat.data.db.BudgetEntity
import dev.marzahn.money_cat.data.db.MoneyCatDatabase
import dev.marzahn.money_cat.logic.forecast.RowKind
import dev.marzahn.money_cat.logic.model.BudgetId
import dev.marzahn.money_cat.logic.model.CategoryId
import dev.marzahn.money_cat.logic.model.Pence
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn

data class BudgetView(val id: BudgetId, val categoryId: CategoryId, val categoryName: String, val amount: Pence, val spent: Pence) {
  val left: Pence get() = maxOf(amount - spent, Pence.ZERO)
}

class BudgetRepository(private val db: MoneyCatDatabase, private val forecasts: ForecastRepository) {
  fun observe(): Flow<List<BudgetView>> = combine(
    db.budgetDao().observeBudgets(),
    db.categoryDao().observeCategories(),
    forecasts.observe(),
  ) { budgets, categories, forecast ->
    val spent = forecast.days.flatMap { it.rows }
      .filter { it.kind == RowKind.BUDGET && it.provenance.spent != null }
      .associate { it.provenance.budgetId to it.provenance.spent!! }
    val names = categories.associate { it.id to it.name }
    budgets.map { budget ->
      BudgetView(
        BudgetId(budget.id), CategoryId(budget.categoryId), names[budget.categoryId].orEmpty(),
        Pence(budget.monthlyAmountPence), spent[BudgetId(budget.id)] ?: Pence.ZERO,
      )
    }.sortedBy { it.categoryName }
  }.flowOn(Dispatchers.Default)

  suspend fun save(categoryId: CategoryId, monthly: Pence, id: BudgetId? = null) = db.write {
    db.budgetDao().upsert(BudgetEntity(id?.value ?: 0, categoryId.value, monthly.value))
  }

  suspend fun delete(id: BudgetId) = db.write { db.budgetDao().delete(id.value) }
}

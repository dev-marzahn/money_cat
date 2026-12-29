package dev.marzahn.money_cat.feature.budgets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.marzahn.money_cat.data.db.CategoryEntity
import dev.marzahn.money_cat.data.repo.BudgetRepository
import dev.marzahn.money_cat.data.repo.BudgetView
import dev.marzahn.money_cat.data.repo.CategoryRepository
import dev.marzahn.money_cat.logic.model.BudgetId
import dev.marzahn.money_cat.logic.model.CategoryId
import dev.marzahn.money_cat.logic.model.Pence
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class BudgetsViewModel(private val budgets: BudgetRepository, categories: CategoryRepository) : ViewModel() {
  val budgetList: StateFlow<List<BudgetView>?> = budgets.observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
  val categories: StateFlow<List<CategoryEntity>> =
    categories.categories().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

  fun save(categoryId: CategoryId, amount: Pence, id: BudgetId?) = viewModelScope.launch { budgets.save(categoryId, amount, id) }

  fun delete(id: BudgetId) = viewModelScope.launch { budgets.delete(id) }
}

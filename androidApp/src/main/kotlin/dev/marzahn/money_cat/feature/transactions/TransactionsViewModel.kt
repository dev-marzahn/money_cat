package dev.marzahn.money_cat.feature.transactions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.marzahn.money_cat.data.db.CategoryEntity
import dev.marzahn.money_cat.data.db.PendingTransactionEntity
import dev.marzahn.money_cat.data.repo.CategoryRepository
import dev.marzahn.money_cat.data.repo.ContractRepository
import dev.marzahn.money_cat.data.repo.TransactionRepository
import dev.marzahn.money_cat.data.repo.TransactionView
import dev.marzahn.money_cat.logic.model.CategoryId
import dev.marzahn.money_cat.logic.model.Contract
import dev.marzahn.money_cat.logic.model.PartId
import dev.marzahn.money_cat.logic.model.TransactionId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TransactionsViewModel(
  private val transactions: TransactionRepository,
  categories: CategoryRepository,
  private val contracts: ContractRepository,
) : ViewModel() {
  private fun <T> Flow<T>.state(initial: T) = stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)

  val booked: StateFlow<List<TransactionView>?> = transactions.observe().state(null)
  val pending: StateFlow<List<PendingTransactionEntity>> = transactions.observePending().state(emptyList())
  val categories: StateFlow<List<CategoryEntity>> = categories.categories().state(emptyList())
  val contractList: StateFlow<List<Contract>> = contracts.observe().state(emptyList())

  val contractOf: StateFlow<Map<Long, Contract>> = combine(contracts.observe(), contracts.observeLinked()) { all, linked ->
    val byPart = all.flatMap { c -> c.parts.map { it.id.value to c } }.toMap()
    linked.mapNotNull { row -> byPart[row.partId]?.let { row.transactionId to it } }.toMap()
  }.flowOn(Dispatchers.Default).state(emptyMap())

  fun setCategory(id: TransactionId, categoryId: CategoryId, saveAsRule: Boolean) =
    viewModelScope.launch { transactions.setCategory(id, categoryId, saveAsRule) }

  fun rename(id: TransactionId, name: String) = viewModelScope.launch { transactions.rename(id, name) }

  fun link(id: TransactionId, partId: PartId) = viewModelScope.launch { contracts.link(id, partId) }

  fun removeFromContract(id: TransactionId) = viewModelScope.launch { contracts.removeFromContract(id) }

  fun createContract(ids: List<Long>, onCreated: (Long) -> Unit) = viewModelScope.launch {
    contracts.createFromTransactions(ids.map(::TransactionId))?.let { onCreated(it.value) }
  }
}

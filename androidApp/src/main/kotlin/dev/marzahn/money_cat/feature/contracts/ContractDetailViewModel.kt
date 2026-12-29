package dev.marzahn.money_cat.feature.contracts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.marzahn.money_cat.data.db.CategoryEntity
import dev.marzahn.money_cat.data.repo.CategoryRepository
import dev.marzahn.money_cat.data.repo.ContractRepository
import dev.marzahn.money_cat.data.repo.ForecastRepository
import dev.marzahn.money_cat.data.repo.TransactionRepository
import dev.marzahn.money_cat.data.repo.TransactionView
import dev.marzahn.money_cat.logic.forecast.ForecastRow
import dev.marzahn.money_cat.logic.forecast.RowKind
import dev.marzahn.money_cat.logic.model.CategoryId
import dev.marzahn.money_cat.logic.model.Contract
import dev.marzahn.money_cat.logic.model.ContractId
import dev.marzahn.money_cat.logic.model.Frequency
import dev.marzahn.money_cat.logic.model.PartId
import dev.marzahn.money_cat.logic.model.Pence
import dev.marzahn.money_cat.logic.model.TransactionId
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month

data class UpcomingPayment(val date: LocalDate, val row: ForecastRow)

data class ContractPayment(val transaction: TransactionView, val partId: PartId)

data class ContractDetail(
  val contract: Contract,
  val upcoming: List<UpcomingPayment>,
  val payments: List<ContractPayment>,
  val excluded: List<ContractPayment>,
) {
  val isCancelled: Boolean get() = contract.parts.all { it.isEnded }
}

class ContractDetailViewModel(
  private val contractId: Long,
  private val contracts: ContractRepository,
  categories: CategoryRepository,
  transactions: TransactionRepository,
  forecasts: ForecastRepository,
) : ViewModel() {
  val categories: StateFlow<List<CategoryEntity>> =
    categories.categories().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

  val detail: StateFlow<ContractDetail?> = combine(
    contracts.observe(),
    contracts.observeLinked(),
    contracts.observeExcluded(),
    transactions.observe(),
    forecasts.observe(),
  ) { all, linked, excluded, txns, forecast ->
    val contract = all.firstOrNull { it.id.value == contractId } ?: return@combine null
    val partIds = contract.parts.map { it.id.value }.toSet()
    val byId = txns.associateBy { it.row.id }
    ContractDetail(
      contract = contract,
      upcoming = forecast.days.flatMap { day ->
        day.rows.filter { it.provenance.contractId == contract.id && it.kind != RowKind.BUDGET }.map { UpcomingPayment(day.date, it) }
      },
      payments = linked.filter { it.partId in partIds }.sortedByDescending { it.bookingDate }
        .mapNotNull { row -> byId[row.transactionId]?.let { ContractPayment(it, PartId(row.partId)) } },
      excluded = excluded.filter { it.partId in partIds }
        .mapNotNull { row -> byId[row.transactionId]?.let { ContractPayment(it, PartId(row.partId)) } }
        .sortedByDescending { it.transaction.row.bookingDate },
    )
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

  private val id get() = ContractId(contractId)

  fun rename(name: String) = viewModelScope.launch { contracts.rename(id, name) }

  fun setCategory(categoryId: CategoryId?) = viewModelScope.launch { contracts.setCategory(id, categoryId) }

  fun setSalary(isSalary: Boolean) = viewModelScope.launch { contracts.setSalary(id, isSalary) }

  fun setAmount(partId: PartId, amount: Pence?) = viewModelScope.launch { contracts.setAmount(partId, amount) }

  fun setFrequency(partId: PartId, frequency: Frequency) = viewModelScope.launch { contracts.setFrequency(partId, frequency) }

  fun setSkippedMonths(partId: PartId, months: Set<Month>) = viewModelScope.launch { contracts.setSkippedMonths(partId, months) }

  fun renamePart(partId: PartId, label: String) = viewModelScope.launch { contracts.renamePart(partId, label) }

  fun addPart() = viewModelScope.launch { contracts.addPart(id) }

  fun removePart(partId: PartId) = viewModelScope.launch { contracts.removePart(partId) }

  fun setCancelled(cancelled: Boolean) = viewModelScope.launch { contracts.setCancelled(id, cancelled) }

  fun delete(onDone: () -> Unit) = viewModelScope.launch {
    contracts.delete(id)
    onDone()
  }

  fun removeFromContract(transactionId: TransactionId) = viewModelScope.launch { contracts.removeFromContract(transactionId) }

  fun addBack(transactionId: TransactionId, partId: PartId) = viewModelScope.launch { contracts.link(transactionId, partId) }

  fun editForecast(partId: PartId, nominalDate: LocalDate, newDate: LocalDate, amount: Pence) =
    viewModelScope.launch { contracts.overrideOccurrence(partId, nominalDate, newDate, amount) }

  fun deleteForecast(partId: PartId, nominalDate: LocalDate) = viewModelScope.launch { contracts.skipOccurrence(partId, nominalDate) }
}

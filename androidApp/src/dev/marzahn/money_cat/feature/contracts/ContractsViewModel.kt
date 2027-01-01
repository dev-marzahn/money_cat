package dev.marzahn.money_cat.feature.contracts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.marzahn.money_cat.data.repo.ContractRepository
import dev.marzahn.money_cat.data.repo.ForecastRepository
import dev.marzahn.money_cat.logic.forecast.RowKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate
import dev.marzahn.money_cat.data.repo.StoredSuggestion
import dev.marzahn.money_cat.data.repo.SuggestionPayments
import dev.marzahn.money_cat.data.repo.SuggestionStore
import dev.marzahn.money_cat.logic.model.Contract
import dev.marzahn.money_cat.logic.model.ContractPart
import dev.marzahn.money_cat.logic.model.Frequency
import dev.marzahn.money_cat.logic.model.SuggestionId
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ContractsViewModel(
  private val suggestionStore: SuggestionStore,
  private val repository: ContractRepository,
  forecasts: ForecastRepository,
) : ViewModel() {
  val nextDates: StateFlow<Map<Long, LocalDate>> = forecasts.observe().map { forecast ->
    buildMap {
      for (day in forecast.days) {
        for (row in day.rows) {
          val id = row.provenance.contractId?.value ?: continue
          if (row.kind == RowKind.EXPECTED || row.kind == RowKind.OVERDUE) putIfAbsent(id, day.date)
        }
      }
    }
  }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

  val suggestions: StateFlow<List<StoredSuggestion>> =
    suggestionStore.observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

  suspend fun payments(stored: StoredSuggestion): SuggestionPayments = suggestionStore.payments(stored.suggestion)
  val contracts: StateFlow<List<Contract>?> =
    repository.observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

  fun accept(id: SuggestionId) = viewModelScope.launch { repository.acceptSuggestion(id) }

  fun dismiss(id: SuggestionId) = viewModelScope.launch { repository.dismissSuggestion(id) }
}

fun intervalLabel(part: ContractPart): String = Frequency.of(part.schedule)?.let(::frequencyLabel)
  ?: "Every ${part.schedule.intervalCount} ${part.schedule.intervalUnit.name.lowercase()}s"

fun frequencyLabel(frequency: Frequency): String = when (frequency) {
  Frequency.WEEKLY -> "Weekly"
  Frequency.TWO_WEEKLY -> "Every two weeks"
  Frequency.FOUR_WEEKLY -> "Four-weekly"
  Frequency.MONTHLY -> "Monthly"
  Frequency.TWO_MONTHLY -> "Every two months"
  Frequency.QUARTERLY -> "Quarterly"
  Frequency.FOUR_MONTHLY -> "Every 4 months"
  Frequency.HALF_YEARLY -> "Semi-annually"
  Frequency.YEARLY -> "Annually"
  Frequency.TWO_YEARLY -> "Every two years"
}

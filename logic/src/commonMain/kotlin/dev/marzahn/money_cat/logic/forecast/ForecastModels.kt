package dev.marzahn.money_cat.logic.forecast

import dev.marzahn.money_cat.logic.calendar.HolidayCalendar
import dev.marzahn.money_cat.logic.model.AmountOrigin
import dev.marzahn.money_cat.logic.model.Budget
import dev.marzahn.money_cat.logic.model.BudgetId
import dev.marzahn.money_cat.logic.model.CategoryId
import dev.marzahn.money_cat.logic.model.Contract
import dev.marzahn.money_cat.logic.model.ContractId
import dev.marzahn.money_cat.logic.model.OccurrenceOverride
import dev.marzahn.money_cat.logic.model.PartId
import dev.marzahn.money_cat.logic.model.Pence
import dev.marzahn.money_cat.logic.model.PlannedId
import dev.marzahn.money_cat.logic.model.PlannedPayment
import dev.marzahn.money_cat.logic.model.Txn
import kotlinx.datetime.LocalDate

const val FORECAST_HORIZON_DAYS = 365

data class ForecastInput(
  val planned: List<PlannedPayment> = emptyList(),
  val lowBalanceThreshold: Pence = Pence.ZERO,
  val today: LocalDate,
  val startBalance: Pence,
  val balanceIncludesPending: Boolean,
  val pending: List<Txn.Pending>,
  val pendingCategories: Map<String, CategoryId>,
  val contracts: List<Contract>,
  val overrides: List<OccurrenceOverride>,
  val linked: Map<PartId, List<Txn.Booked>>,
  val budgets: List<Budget>,
  val categoryNames: Map<CategoryId, String>,
  val bookedSpending: Map<CategoryId, Pence>,
  val calendar: HolidayCalendar,
  val horizonDays: Int = FORECAST_HORIZON_DAYS,
)

data class Forecast(val days: List<ForecastDay>, val summary: PaydaySummary, val lowBalance: LowBalanceWarning? = null)

data class ForecastDay(val date: LocalDate, val rows: List<ForecastRow>, val endBalance: Pence, val belowThreshold: Boolean = false)

data class LowBalanceWarning(val threshold: Pence, val from: LocalDate, val lowest: Pence, val lowestDate: LocalDate)

enum class RowKind { EXPECTED, OVERDUE, PENDING, BUDGET, PLANNED }

data class ForecastRow(
  val key: String,
  val kind: RowKind,
  val label: String,
  val amount: Pence,
  val provenance: Provenance,
)

data class Provenance(
  val contractId: ContractId? = null,
  val partId: PartId? = null,
  val nominalDate: LocalDate? = null,
  val amountOrigin: AmountOrigin? = null,
  val shiftedFrom: LocalDate? = null,
  val holidayName: String? = null,
  val overridden: Boolean = false,
  val budgetId: BudgetId? = null,
  val spent: Pence? = null,
  val plannedId: PlannedId? = null,
)

data class PaydaySummary(
  val nextSalary: LocalDate?,
  val daysLeft: Int?,
  val moneyLeft: Pence?,
  val lowestBalance: Pence,
  val lowestBalanceDate: LocalDate,
)

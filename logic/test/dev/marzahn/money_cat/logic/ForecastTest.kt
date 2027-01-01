package dev.marzahn.money_cat.logic

import dev.marzahn.money_cat.logic.calendar.HolidayCalendar
import dev.marzahn.money_cat.logic.forecast.ForecastInput
import dev.marzahn.money_cat.logic.forecast.RowKind
import dev.marzahn.money_cat.logic.forecast.forecast
import dev.marzahn.money_cat.logic.model.AmountChange
import dev.marzahn.money_cat.logic.model.AmountOrigin
import dev.marzahn.money_cat.logic.model.Budget
import dev.marzahn.money_cat.logic.model.BudgetId
import dev.marzahn.money_cat.logic.model.CategoryId
import dev.marzahn.money_cat.logic.model.Contract
import dev.marzahn.money_cat.logic.model.ContractId
import dev.marzahn.money_cat.logic.model.ContractPart
import dev.marzahn.money_cat.logic.model.Direction
import dev.marzahn.money_cat.logic.model.PartId
import dev.marzahn.money_cat.logic.model.Pence
import dev.marzahn.money_cat.logic.model.PlannedId
import dev.marzahn.money_cat.logic.model.PlannedPayment
import dev.marzahn.money_cat.logic.model.Schedule
import dev.marzahn.money_cat.logic.model.ShiftRule
import dev.marzahn.money_cat.logic.model.TransactionId
import dev.marzahn.money_cat.logic.model.Txn
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.datetime.LocalDate

class ForecastTest {
  private val calendar = HolidayCalendar()
  private val groceries = CategoryId(7)

  private fun d(y: Int, m: Int, day: Int) = LocalDate(y, m, day)

  private fun contract(id: Long, name: String, direction: Direction, schedule: Schedule, pence: Long, salary: Boolean = false) =
    Contract(
      ContractId(id), name, null, direction, salary,
      listOf(ContractPart(PartId(id), name, schedule, schedule.anchor, listOf(AmountChange(schedule.anchor, Pence(pence), AmountOrigin.DETECTED)))),
    )

  private val rent = contract(1, "Rent", Direction.OUT, Schedule.monthly(d(2026, 10, 1), ShiftRule.NONE), 80000)
  private val rentPaid = mapOf(PartId(1) to listOf(Txn.Booked(TransactionId(1), d(2026, 10, 1), Pence(-80000), "LANDLORD")))

  private fun input(
    today: LocalDate,
    contracts: List<Contract> = listOf(rent),
    linked: Map<PartId, List<Txn.Booked>> = rentPaid,
    pending: List<Txn.Pending> = emptyList(),
    includesPending: Boolean = false,
    budgets: List<Budget> = emptyList(),
    spending: Map<CategoryId, Pence> = emptyMap(),
    pendingCategories: Map<String, CategoryId> = emptyMap(),
    planned: List<PlannedPayment> = emptyList(),
    threshold: Pence = Pence.ZERO,
  ) = ForecastInput(
    planned = planned,
    lowBalanceThreshold = threshold,
    today = today,
    startBalance = Pence(100000),
    balanceIncludesPending = includesPending,
    pending = pending,
    pendingCategories = pendingCategories,
    contracts = contracts,
    overrides = emptyList(),
    linked = linked,
    budgets = budgets,
    categoryNames = mapOf(groceries to "Groceries"),
    bookedSpending = spending,
    calendar = calendar,
  )

  @Test
  fun aPlannedPaymentIsARowOnItsDate() {
    val plan = PlannedPayment(PlannedId(3), "Car service", d(2026, 10, 20), Pence(-25000))
    val days = forecast(input(d(2026, 10, 15), planned = listOf(plan))).days
    val day = days.single { d -> d.rows.any { it.provenance.plannedId == PlannedId(3) } }
    assertEquals(d(2026, 10, 20), day.date)
    assertEquals(RowKind.PLANNED, day.rows.single().kind)
    assertEquals(Pence(100000 - 25000), day.endBalance)
  }

  @Test
  fun aPlannedPaymentPastItsDateStaysOverdueOnToday() {
    val plan = PlannedPayment(PlannedId(3), "Car service", d(2026, 10, 12), Pence(-25000))
    val today = forecast(input(d(2026, 10, 15), planned = listOf(plan))).days.first()
    val row = today.rows.single { it.provenance.plannedId == PlannedId(3) }
    assertEquals(RowKind.OVERDUE, row.kind)
    assertEquals(d(2026, 10, 12), row.provenance.nominalDate)
  }

  @Test
  fun lowBalanceWarnsAboutTheFirstDipBelowTheThreshold() {
    val result = forecast(input(d(2026, 10, 15), threshold = Pence(30000)))
    val warning = result.lowBalance!!
    assertEquals(d(2026, 11, 1), warning.from)
    assertEquals(Pence(20000), warning.lowest)
    assertEquals(true, result.days.first { it.date == warning.from }.belowThreshold)
    assertEquals(false, result.days.first().belowThreshold)
  }

  @Test
  fun noWarningWhileTheBalanceStaysAboveTheThreshold() {
    assertNull(forecast(input(d(2026, 10, 15))).lowBalance)
  }

  @Test
  fun coversThreeHundredSixtyFiveDaysFromToday() {
    val days = forecast(input(d(2026, 10, 15))).days
    assertEquals(365, days.size)
    assertEquals(d(2026, 10, 15), days.first().date)
  }

  @Test
  fun rentDueOnTheFirstShowsOnTodayAsOverdueFromTheSecond() {
    val onFirst = forecast(input(d(2026, 11, 1))).days.first()
    assertEquals(listOf(RowKind.EXPECTED), onFirst.rows.map { it.kind })

    val onSecond = forecast(input(d(2026, 11, 2))).days.first()
    assertEquals(listOf(RowKind.OVERDUE), onSecond.rows.map { it.kind })
    assertEquals(d(2026, 11, 1), onSecond.rows.single().provenance.nominalDate)
    assertEquals(Pence(20000), onSecond.endBalance)
  }

  @Test
  fun overdueRowsStackOnToday() {
    val today = forecast(input(d(2027, 1, 5))).days.first()
    assertEquals(3, today.rows.count { it.kind == RowKind.OVERDUE })
  }

  @Test
  fun contractCreatedFromTransactionsHasNoPastOverdueRows() {
    val days = forecast(input(d(2026, 10, 15))).days
    assertEquals(0, days.sumOf { day -> day.rows.count { it.kind == RowKind.OVERDUE } })
    assertEquals(listOf(RowKind.EXPECTED), days.first { it.date == d(2026, 11, 1) }.rows.map { it.kind })
  }

  @Test
  fun partlySpentBudgetRowIsNeverNegative() {
    val budget = Budget(BudgetId(1), groceries, Pence(30000))
    val days = forecast(input(d(2026, 11, 10), budgets = listOf(budget), spending = mapOf(groceries to Pence(45000)))).days
    val row = days.first { it.date == d(2026, 11, 30) }.rows.single { it.kind == RowKind.BUDGET }
    assertEquals(Pence.ZERO, row.amount)
    val december = days.first { it.date == d(2026, 12, 31) }.rows.single { it.kind == RowKind.BUDGET }
    assertEquals(Pence(-30000), december.amount)
  }

  @Test
  fun pendingGroceriesCountTowardsTheBudget() {
    val budget = Budget(BudgetId(1), groceries, Pence(30000))
    val pending = listOf(Txn.Pending("p1", d(2026, 11, 9), Pence(-5000), "TESCO"))
    val days = forecast(
      input(
        d(2026, 11, 10), budgets = listOf(budget), spending = mapOf(groceries to Pence(10000)), pending = pending,
        pendingCategories = mapOf("p1" to groceries),
      ),
    ).days
    val row = days.first { it.date == d(2026, 11, 30) }.rows.single { it.kind == RowKind.BUDGET }
    assertEquals(Pence(-15000), row.amount)
  }

  @Test
  fun matchedPendingPaymentIsShownOnceWhenTheBalanceExcludesPending() {
    val pending = listOf(Txn.Pending("p1", d(2026, 11, 1), Pence(-80000), "LANDLORD"))
    val linked = mapOf(PartId(1) to listOf(Txn.Booked(TransactionId(1), d(2026, 10, 1), Pence(-80000), "LANDLORD")))
    val days = forecast(input(d(2026, 11, 2), linked = linked, pending = pending)).days
    val rows = days.first().rows
    assertEquals(listOf(RowKind.PENDING), rows.map { it.kind })
    assertEquals(Pence(20000), days.first().endBalance)
    assertEquals(listOf(RowKind.EXPECTED), days.first { it.date == d(2026, 12, 1) }.rows.map { it.kind })
  }

  @Test
  fun matchedPendingPaymentIsHiddenWhenTheBalanceIncludesPending() {
    val pending = listOf(Txn.Pending("p1", d(2026, 11, 1), Pence(-80000), "LANDLORD"))
    val days = forecast(input(d(2026, 11, 2), pending = pending, includesPending = true)).days
    assertEquals(emptyList(), days.first().rows)
    assertEquals(Pence(100000), days.first().endBalance)
  }

  @Test
  fun paydaySummarySubtractsTheRemainingBudgetWhenSalaryIsBeforeMonthEnd() {
    val salary = contract(2, "Salary", Direction.IN, Schedule.lastWorkingDay(d(2026, 10, 30)), 250000, salary = true)
    val linked = rentPaid + (PartId(2) to listOf(Txn.Booked(TransactionId(2), d(2026, 10, 30), Pence(250000), "ACME")))
    val budget = Budget(BudgetId(1), groceries, Pence(30000))
    val result = forecast(
      input(
        d(2026, 11, 2), contracts = listOf(rent, salary), linked = linked, budgets = listOf(budget),
        spending = mapOf(groceries to Pence(10000)),
      ),
    )
    assertEquals(d(2026, 11, 30), result.summary.nextSalary)
    assertEquals(28, result.summary.daysLeft)
    assertEquals(Pence(0), result.summary.moneyLeft)
  }

  @Test
  fun noSalaryContractShowsOnlyTheLowestBalance() {
    val summary = forecast(input(d(2026, 10, 15))).summary
    assertNull(summary.nextSalary)
    assertNull(summary.moneyLeft)
    assertEquals(Pence(20000), summary.lowestBalance)
    assertEquals(d(2026, 11, 1), summary.lowestBalanceDate)
  }
}

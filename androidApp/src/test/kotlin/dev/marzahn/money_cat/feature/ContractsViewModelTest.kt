package dev.marzahn.money_cat.feature

import dev.marzahn.money_cat.feature.contracts.frequencyLabel
import dev.marzahn.money_cat.feature.contracts.intervalLabel
import dev.marzahn.money_cat.logic.model.AmountChange
import dev.marzahn.money_cat.logic.model.AmountOrigin
import dev.marzahn.money_cat.logic.model.Contract
import dev.marzahn.money_cat.logic.model.ContractId
import dev.marzahn.money_cat.logic.model.ContractPart
import dev.marzahn.money_cat.logic.model.Direction
import dev.marzahn.money_cat.logic.model.Frequency
import dev.marzahn.money_cat.logic.model.IntervalUnit
import dev.marzahn.money_cat.logic.model.PartId
import dev.marzahn.money_cat.logic.model.Pence
import dev.marzahn.money_cat.logic.model.Schedule
import dev.marzahn.money_cat.logic.schedule.monthlyCost
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month

class ContractsViewModelTest {
  private val start = LocalDate(2026, 5, 1)

  private fun part(schedule: Schedule, pence: Long) =
    ContractPart(PartId(1), "Main", schedule, start, listOf(AmountChange(start, Pence(pence), AmountOrigin.DETECTED)))

  @Test
  fun monthlyCostCountsSkippedMonths() {
    val part = part(Schedule.monthlyExcluding(start, setOf(Month.FEBRUARY, Month.MARCH, Month.APRIL)), 19000)
    val contract = Contract(ContractId(1), "Council tax", null, Direction.OUT, false, listOf(part))
    assertEquals(Pence(14250), monthlyCost(contract))
  }

  @Test
  fun frequenciesUseFinanzgurusNamesPlusFourWeekly() {
    assertEquals("Semi-annually", frequencyLabel(Frequency.HALF_YEARLY))
    assertEquals("Four-weekly", intervalLabel(part(Schedule.fourWeekly(start), 100)))
    assertEquals("Every 5 weeks", intervalLabel(part(Schedule(5, IntervalUnit.WEEK, start), 100)))
  }
}

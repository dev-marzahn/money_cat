package dev.marzahn.money_cat.logic

import dev.marzahn.money_cat.logic.calendar.HolidayCalendar
import dev.marzahn.money_cat.logic.calendar.nextWorkingDay
import dev.marzahn.money_cat.logic.detection.Fingerprint
import dev.marzahn.money_cat.logic.detection.detect
import dev.marzahn.money_cat.logic.model.Direction
import dev.marzahn.money_cat.logic.model.IntervalUnit
import dev.marzahn.money_cat.logic.model.Pence
import dev.marzahn.money_cat.logic.model.ShiftRule
import dev.marzahn.money_cat.logic.model.TransactionId
import dev.marzahn.money_cat.logic.model.Txn
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import kotlinx.datetime.plus

class ContractDetectorTest {
  private val calendar = HolidayCalendar()
  private var nextId = 1L

  private fun d(y: Int, m: Int, day: Int) = LocalDate(y, m, day)

  private fun tx(date: LocalDate, pence: Long, text: String) = Txn.Booked(TransactionId(nextId++), date, Pence(pence), text)

  @Test
  fun twoPaymentsAMonthApartAreASuspectedMonthlyContract() {
    val txns = listOf(tx(d(2026, 9, 10), -1099, "SPOTIFY"), tx(d(2026, 10, 12), -1099, "SPOTIFY"))
    val suggestion = detect(txns, emptySet(), calendar).single()
    assertEquals(Fingerprint("SPOTIFY", Direction.OUT, 1, IntervalUnit.MONTH), suggestion.fingerprint)
    val part = suggestion.contract.parts.single()
    assertEquals(Pence(1099), part.currentAmount)
    assertEquals(2, suggestion.basis.size)
  }

  @Test
  fun monthlyPaymentsGiveDayOfMonthShiftAndAnchor() {
    val txns = (1..6).map { m -> tx(calendar.nextWorkingDay(d(2026, m, 1)), -80000, "LANDLORD") }
    val part = detect(txns, emptySet(), calendar).single().contract.parts.single()
    assertEquals(1, part.schedule.dayOfMonth)
    assertEquals(ShiftRule.NEXT_WORKING_DAY, part.schedule.shift)
    assertEquals(d(2026, 6, 1), part.schedule.anchor)
    assertEquals(d(2026, 1, 2), part.startDate)
  }

  @Test
  fun salaryOnTheLastWorkingDayIsMonthly() {
    val txns = listOf(d(2026, 1, 30), d(2026, 2, 27), d(2026, 3, 31), d(2026, 4, 30), d(2026, 5, 29)).map { tx(it, 265000, "ACME LTD SALARY") }
    val part = detect(txns, emptySet(), calendar).single().contract.parts.single()
    assertEquals(IntervalUnit.MONTH, part.schedule.intervalUnit)
    assertEquals(dev.marzahn.money_cat.logic.model.LAST_DAY_OF_MONTH, part.schedule.dayOfMonth)
    assertEquals(ShiftRule.PREVIOUS_WORKING_DAY, part.schedule.shift)
  }

  @Test
  fun fourWeeklyWinsWhenTheDayOfMonthDrifts() {
    val start = d(2026, 1, 2)
    val txns = (0..4).map { tx(start.plus(it * 28, DateTimeUnit.DAY), 120000, "ACME PAYROLL") }
    val suggestion = detect(txns, emptySet(), calendar).single()
    assertEquals(Fingerprint("ACME PAYROLL", Direction.IN, 4, IntervalUnit.WEEK), suggestion.fingerprint)
  }

  @Test
  fun weeklyPayments() {
    val txns = (0..3).map { tx(d(2026, 3, 2).plus(it * 7, DateTimeUnit.DAY), -500, "GYM") }
    assertEquals(IntervalUnit.WEEK, detect(txns, emptySet(), calendar).single().fingerprint.intervalUnit)
  }

  @Test
  fun yearlyPayments() {
    val txns = listOf(tx(d(2024, 3, 5), -9900, "AMAZON PRIME"), tx(d(2025, 3, 5), -9900, "AMAZON PRIME"), tx(d(2026, 3, 9), -9900, "AMAZON PRIME"))
    assertEquals(Fingerprint("AMAZON PRIME", Direction.OUT, 1, IntervalUnit.YEAR), detect(txns, emptySet(), calendar).single().fingerprint)
  }

  @Test
  fun councilTaxBecomesOneTwoPartContract() {
    val txns = mutableListOf<Txn.Booked>()
    for (year in listOf(2024, 2025)) {
      txns += tx(calendar.nextWorkingDay(d(year, 4, 1)), if (year == 2024) -25000 else -26000, "WANDSWORTH COUNCIL")
      for (m in 5..13) {
        val y = if (m > 12) year + 1 else year
        txns += tx(calendar.nextWorkingDay(d(y, (m - 1) % 12 + 1, 1)), if (year == 2024) -18000 else -19000, "WANDSWORTH COUNCIL")
      }
    }
    val suggestion = detect(txns, emptySet(), calendar).single()
    val (first, rest) = suggestion.contract.parts
    assertEquals(IntervalUnit.YEAR, first.schedule.intervalUnit)
    assertEquals(Month.APRIL, first.schedule.anchor.month)
    assertEquals(Pence(26000), first.currentAmount)
    assertEquals(IntervalUnit.MONTH, rest.schedule.intervalUnit)
    assertEquals(setOf(Month.FEBRUARY, Month.MARCH, Month.APRIL), rest.schedule.excludedMonths)
    assertEquals(Pence(19000), rest.currentAmount)
    assertEquals(2, suggestion.basis.count { it.partIndex == 0 })
    assertEquals(18, suggestion.basis.count { it.partIndex == 1 })
  }

  @Test
  fun irregularGroupIsRejected() {
    val txns = listOf(d(2026, 1, 3), d(2026, 1, 9), d(2026, 2, 20), d(2026, 3, 1)).map { tx(it, -450, "PRET A MANGER") }
    assertEquals(emptyList(), detect(txns, emptySet(), calendar))
  }

  @Test
  fun dismissedFingerprintIsNotProposed() {
    val txns = listOf(tx(d(2026, 9, 10), -1099, "SPOTIFY"), tx(d(2026, 10, 10), -1099, "SPOTIFY"))
    val dismissed = setOf(Fingerprint("SPOTIFY", Direction.OUT, 1, IntervalUnit.MONTH))
    assertEquals(emptyList(), detect(txns, dismissed, calendar))
  }

  @Test
  fun aNewAmountRepeatedTwiceBecomesAnAmountChange() {
    val amounts = listOf(-1099L, -1099, -1099, -1299, -1299)
    val txns = amounts.mapIndexed { i, a -> tx(d(2026, i + 1, 10), a, "NETFLIX") }
    val part = detect(txns, emptySet(), calendar).single().contract.parts.single()
    assertEquals(listOf(Pence(1099), Pence(1299)), part.amounts.sortedBy { it.effectiveFrom }.map { it.amount })
    assertEquals(d(2026, 4, 10), part.amounts.maxBy { it.effectiveFrom }.effectiveFrom)
  }

  @Test
  fun salaryPaidEarlyBeforeChristmasStaysMonthly() {
    val dates = listOf(d(2025, 10, 28), d(2025, 11, 28), d(2025, 12, 19), d(2026, 1, 28), d(2026, 2, 27), d(2026, 3, 27))
    val suggestion = detect(dates.map { tx(it, 300000, "ACME LTD SALARY") }, emptySet(), calendar).single()
    assertEquals(Fingerprint("ACME LTD SALARY", Direction.IN, 1, IntervalUnit.MONTH), suggestion.fingerprint)
    assertEquals(6, suggestion.basis.size)
  }

  @Test
  fun anExtraPaymentToTheSameMerchantDoesNotHideTheContract() {
    val monthly = (1..8).map { m -> tx(d(2026, m, 4), -1000, "CLOUDHOST") }
    val extra = tx(d(2026, 5, 19), -2500, "CLOUDHOST")
    val suggestion = detect(monthly + extra, emptySet(), calendar).single()
    assertEquals(IntervalUnit.MONTH, suggestion.fingerprint.intervalUnit)
    assertEquals(monthly.map { it.id }.toSet(), suggestion.basis.map { it.transactionId }.toSet())
  }

  @Test
  fun frequentIrregularSpendingIsNotAContract() {
    val txns = (0 until 60).map { tx(d(2026, 1, 1).plus(it * 4 + it % 2, DateTimeUnit.DAY), -1800, "DELIVERY APP") }
    assertEquals(emptyList(), detect(txns, emptySet(), calendar))
  }

  @Test
  fun twoPaymentsAWeekApartAreNotAContract() {
    val txns = listOf(tx(d(2026, 10, 19), -9900, "AI SUB"), tx(d(2026, 10, 26), -9900, "AI SUB"))
    assertEquals(emptyList(), detect(txns, emptySet(), calendar))
  }

  @Test
  fun aPaymentTakenTheDayBeforeTheMonthStartsDoesNotExcludeThatMonth() {
    val dates = listOf(d(2025, 1, 31), d(2025, 3, 3), d(2025, 3, 31), d(2025, 5, 1), d(2025, 6, 2), d(2025, 7, 1), d(2025, 8, 1)) +
      listOf(d(2025, 9, 1), d(2025, 10, 1), d(2025, 11, 3), d(2025, 12, 1), d(2026, 1, 2), d(2026, 2, 2), d(2026, 3, 2), d(2026, 3, 31), d(2026, 5, 1))
    val suggestion = detect(dates.map { tx(it, -850, "VIDEO SUB") }, emptySet(), calendar).single()
    assertEquals(emptySet(), suggestion.contract.parts.single().schedule.excludedMonths)
    assertEquals(dates.size, suggestion.basis.size)
  }

  @Test
  fun twoPaymentsAYearAndAWeekApartAreNotAContract() {
    val txns = listOf(tx(d(2025, 11, 3), 3200, "SHOP REFUND"), tx(d(2026, 11, 9), 4700, "SHOP REFUND"))
    assertEquals(emptyList(), detect(txns, emptySet(), calendar))
  }

  @Test
  fun aYearlyRenewalAtANewPriceIsASuspectedContract() {
    val txns = listOf(tx(d(2025, 3, 12), -800, "PASSWORD MANAGER"), tx(d(2026, 3, 12), -1200, "PASSWORD MANAGER"))
    assertEquals(IntervalUnit.YEAR, detect(txns, emptySet(), calendar).single().fingerprint.intervalUnit)
  }

  @Test
  fun aSubscriptionRestartedAfterABreakExcludesNoMonths() {
    val before = (0..6).map { tx(d(2024, 12, 13).plus(it, DateTimeUnit.MONTH), -750, "CHAT APP") }
    val after = listOf(tx(d(2026, 10, 13), -760, "CHAT APP"), tx(d(2026, 11, 13), -760, "CHAT APP"))
    val part = detect(before + after, emptySet(), calendar).single().contract.parts.single()
    assertEquals(emptySet(), part.schedule.excludedMonths)
  }

  @Test
  fun aContractThatStoppedIsNotProposed() {
    val txns = (1..6).map { m -> tx(d(2025, m, 22), -1500, "DESIGN TOOL") }
    assertEquals(emptyList(), detect(txns, emptySet(), calendar, today = d(2026, 11, 16)))
  }

  @Test
  fun aPaymentAFewDaysLateStillCountsAsActive() {
    val txns = (4..10).map { m -> tx(d(2026, m, 13), -2400, "VIDEO SITE") }
    assertEquals(1, detect(txns, emptySet(), calendar, today = d(2026, 11, 16)).size)
  }

  @Test
  fun aSeriesMoreThanAWeekOverdueHasStopped() {
    val txns = (4..9).map { m -> tx(d(2026, m, 28), 300000, "ACME LTD SALARY") }
    assertEquals(emptyList(), detect(txns, emptySet(), calendar, today = d(2026, 11, 16)))
  }

  @Test
  fun aSalaryUnderANewNameContinuesTheOldSeries() {
    val old = (4..9).map { m -> tx(d(2026, m, 28), 300000, "ACME LTD SALARY") }
    val renamed = tx(d(2026, 10, 28), 301000, "ACME GROUP PAYROLL")
    val suggestion = detect(old + renamed, emptySet(), calendar, today = d(2026, 11, 16)).single()
    assertEquals(Fingerprint("ACME GROUP PAYROLL", Direction.IN, 1, IntervalUnit.MONTH), suggestion.fingerprint)
    assertEquals("ACME GROUP PAYROLL", suggestion.contract.name)
    assertEquals(7, suggestion.basis.size)
  }

  @Test
  fun aNewMerchantWithADifferentAmountIsNotARename() {
    val old = (4..9).map { m -> tx(d(2026, m, 28), -1500, "DESIGN TOOL") }
    val other = tx(d(2026, 10, 28), -4999, "GAME STORE")
    assertEquals(emptyList(), detect(old + other, emptySet(), calendar, today = d(2026, 11, 16)))
  }

  @Test
  fun groupsAreSeparateByDirection() {
    val txns = listOf(tx(d(2026, 9, 10), -1000, "J SMITH"), tx(d(2026, 10, 10), 1000, "J SMITH"))
    assertTrue(detect(txns, emptySet(), calendar).isEmpty())
  }
}

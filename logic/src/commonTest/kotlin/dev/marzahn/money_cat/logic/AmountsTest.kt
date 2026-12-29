package dev.marzahn.money_cat.logic

import dev.marzahn.money_cat.logic.detection.currentAmount
import dev.marzahn.money_cat.logic.model.Frequency
import dev.marzahn.money_cat.logic.model.IntervalUnit
import dev.marzahn.money_cat.logic.model.Pence
import dev.marzahn.money_cat.logic.model.Schedule
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.datetime.LocalDate

class AmountsTest {
  private fun p(vararg values: Long) = values.map(::Pence)

  @Test
  fun stableAmountsGiveTheMedianOfTheLastThree() {
    assertEquals(Pence(1000), currentAmount(p(900, 1000, 1010, 990)))
  }

  @Test
  fun aPriceRiseTakesTheLatestPayment() {
    assertEquals(Pence(1299), currentAmount(p(1099, 1099, 1299)))
  }

  @Test
  fun fewerThanThreePaymentsTakeTheLatest() {
    assertEquals(Pence(500), currentAmount(p(450, 500)))
  }

  @Test
  fun frequencyOfASchedule() {
    val anchor = LocalDate(2026, 1, 1)
    assertEquals(Frequency.FOUR_WEEKLY, Frequency.of(Schedule.fourWeekly(anchor)))
    assertEquals(Frequency.HALF_YEARLY, Frequency.of(Schedule(6, IntervalUnit.MONTH, anchor, 1)))
    assertNull(Frequency.of(Schedule(5, IntervalUnit.WEEK, anchor)))
  }
}

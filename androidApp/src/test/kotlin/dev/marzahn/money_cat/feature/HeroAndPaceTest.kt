package dev.marzahn.money_cat.feature

import dev.marzahn.money_cat.feature.forecast.verdict
import dev.marzahn.money_cat.logic.forecast.LowBalanceWarning
import dev.marzahn.money_cat.logic.model.Pence
import dev.marzahn.money_cat.ui.components.Tone
import dev.marzahn.money_cat.ui.components.budgetPace
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDate

class HeroAndPaceTest {
  private val today = LocalDate(2026, 11, 16)

  @Test
  fun verdictSaysTheBalanceStaysAboveTheThresholdUntilPayday() {
    val v = verdict(warning = null, threshold = Pence.ZERO, today = today, daysToPayday = 14)
    assertEquals("Stays above £0.00 until payday", v.text)
    assertEquals(Tone.Income, v.tone)
  }

  @Test
  fun verdictWithoutPaydayCoversThirtyDays() {
    assertEquals("Stays above £0.00 for the next 30 days", verdict(null, Pence.ZERO, today, daysToPayday = null).text)
  }

  @Test
  fun verdictNamesTheDayTheBalanceFallsBelow() {
    val warning = LowBalanceWarning(Pence(-50_000), LocalDate(2026, 11, 23), Pence(-61_000), LocalDate(2026, 11, 25))
    val v = verdict(warning, Pence(-50_000), today, daysToPayday = 14)
    assertEquals("Below −£500.00 from Mon 23 Nov", v.text)
    assertEquals(Tone.Warning, v.tone)
  }

  @Test
  fun verdictSaysTodayWhenAlreadyBelow() {
    val warning = LowBalanceWarning(Pence.ZERO, today, Pence(-1_000), today)
    val v = verdict(warning, Pence.ZERO, today, daysToPayday = 14)
    assertEquals("Below £0.00 today", v.text)
    assertEquals(Tone.Warning, v.tone)
  }

  @Test
  fun paceComparesSpendingWithTheMonth() {
    val ahead = budgetPace(Pence(17_937), Pence(25_000), dayOfMonth = 16, daysInMonth = 30)
    assertTrue(ahead.ahead)
    assertFalse(ahead.over)
    val onTrack = budgetPace(Pence(12_000), Pence(25_000), dayOfMonth = 16, daysInMonth = 30)
    assertFalse(onTrack.ahead)
    assertTrue(budgetPace(Pence(26_000), Pence(25_000), 16, 30).over)
  }
}

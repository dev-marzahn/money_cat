package dev.marzahn.money_cat.feature

import dev.marzahn.money_cat.logic.model.Pence
import dev.marzahn.money_cat.ui.format.formatDay
import dev.marzahn.money_cat.ui.format.formatMoney
import dev.marzahn.money_cat.ui.format.parseMoney
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.datetime.LocalDate

class MoneyFormatTest {
  @Test
  fun poundsWithGroupingAndUnicodeMinus() {
    assertEquals("£1,234.56", formatMoney(Pence(123456)))
    assertEquals("−£12.30", formatMoney(Pence(-1230)))
  }

  @Test
  fun daysInBritishFormat() {
    assertEquals("Sat 7 Nov", formatDay(LocalDate(2026, 11, 7)))
  }

  @Test
  fun typedAmounts() {
    assertEquals(Pence(123450), parseMoney("£1,234.5"))
    assertEquals(Pence(1200), parseMoney("12"))
    assertNull(parseMoney("12.345"))
  }
}

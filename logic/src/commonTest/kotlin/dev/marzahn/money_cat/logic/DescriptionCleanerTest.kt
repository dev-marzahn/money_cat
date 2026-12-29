package dev.marzahn.money_cat.logic

import dev.marzahn.money_cat.logic.text.DescriptionCleaner
import dev.marzahn.money_cat.logic.text.PatternRule
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DescriptionCleanerTest {
  @Test
  fun cardPaymentLosesPrefixStoreNumberAndDate() {
    assertEquals("TESCO STORES", DescriptionCleaner.clean("CARD PAYMENT TO TESCO STORES 2041 ON 12/03"))
  }

  @Test
  fun sortCodeAndAccountNumberAreRemoved() {
    assertEquals("J SMITH RENT", DescriptionCleaner.clean("Faster Payment J Smith 30-94-57 12345678 rent"))
  }

  @Test
  fun cardFragmentsTimesAndShortDatesAreRemoved() {
    assertEquals("AMAZON PRIME", DescriptionCleaner.clean("amazon  prime *1234 12MAR26 14:05"))
  }

  @Test
  fun directDebitPrefixIsRemoved() {
    assertEquals("OCTOPUS ENERGY", DescriptionCleaner.clean("DIRECT DEBIT OCTOPUS ENERGY"))
  }

  @Test
  fun paymentReferencesAreRemoved() {
    assertEquals("ACME LTD SALARY", DescriptionCleaner.clean("ACME LTD SALARY 12345678901234000N"))
    assertEquals("ACME LTD SALARY", DescriptionCleaner.clean("ACME LTD SALARY 23456789012345000N"))
    assertEquals("AMAZON PRIME", DescriptionCleaner.clean("AMAZON PRIME*123AB4CD5"))
    assertEquals("SUPPLIER LTD", DescriptionCleaner.clean("SUPPLIER LTD 1A2345678 EXAMPLE00A1234BCD5"))
    assertEquals("J SMITH SENT FROM MONZO", DescriptionCleaner.clean("J SMITH SENT FROM MONZO AB1C2DE3FGHIJKLMNO"))
    assertEquals("J SMITH SENT FROM REVOLUT", DescriptionCleaner.clean("J SMITH SENT FROM REVOLUT REV123456789012345"))
    assertEquals("BOLT.EU/O", DescriptionCleaner.clean("BOLT.EU/O/1234567890"))
  }

  @Test
  fun namesWithDigitsAreKept() {
    assertEquals("1XPHOTO PRINTS PACK", DescriptionCleaner.clean("1XPHOTO PRINTS PACK"))
    assertEquals("4SEASONS FLOWER SH", DescriptionCleaner.clean("4SEASONS FLOWER SH"))
    assertEquals("1PASSWORD", DescriptionCleaner.clean("1PASSWORD"))
    assertEquals("1XNOTEBOOK APP PRO", DescriptionCleaner.clean("1XNOTEBOOK APP PRO"))
    assertEquals("2CO.COM|EXAMPLE GROUP", DescriptionCleaner.clean("2CO.COM|EXAMPLE GROUP"))
    assertEquals("PAYPAL *PYPL ORDER3", DescriptionCleaner.clean("PAYPAL *PYPL ORDER3"))
  }

  @Test
  fun rulesMatchCaseInsensitiveContains() {
    assertTrue(DescriptionCleaner.matches("tesco", "TESCO STORES"))
    assertFalse(DescriptionCleaner.matches("sainsbury", "TESCO STORES"))
  }

  @Test
  fun longestMatchingRuleWins() {
    data class Rule(override val pattern: String, val name: String) : PatternRule
    val rules = listOf(Rule("TESCO", "Tesco"), Rule("TESCO STORES", "Tesco Superstore"), Rule("ALDI", "Aldi"))
    assertEquals("Tesco Superstore", DescriptionCleaner.bestRule(rules, "TESCO STORES")?.name)
    assertEquals(null, DescriptionCleaner.bestRule(rules, "LIDL"))
  }
}

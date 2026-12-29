package dev.marzahn.money_cat.data

import dev.marzahn.money_cat.data.db.Converters
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month

class ConvertersTest {
  @Test
  fun datesAndInstantsRoundTrip() {
    val date = LocalDate(2028, 2, 29)
    assertEquals(date, Converters.stringToLocalDate(Converters.localDateToString(date)))
    val instant = Instant.parse("2026-11-06T10:15:30.123Z")
    assertEquals(instant, Converters.millisToInstant(Converters.instantToMillis(instant)))
  }

  @Test
  fun monthBitmaskStartsWithJanuaryAtBitZero() {
    assertEquals(1, Converters.monthsToBits(setOf(Month.JANUARY)))
    assertEquals(0b110, Converters.monthsToBits(setOf(Month.FEBRUARY, Month.MARCH)))
    val all = Month.entries.toSet()
    assertEquals(all, Converters.bitsToMonths(Converters.monthsToBits(all)))
    assertEquals(emptySet(), Converters.bitsToMonths(0))
  }
}

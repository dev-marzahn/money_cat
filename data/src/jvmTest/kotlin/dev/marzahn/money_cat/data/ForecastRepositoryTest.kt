package dev.marzahn.money_cat.data

import app.cash.turbine.test
import dev.marzahn.money_cat.data.ai.Categoriser
import dev.marzahn.money_cat.data.repo.ForecastRepository
import dev.marzahn.money_cat.logic.calendar.HolidayCalendar
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class ForecastRepositoryTest {
  private val db = inMemoryDatabase()

  @AfterTest
  fun close() = db.close()

  private fun TestScope.clockFrom(start: Instant) = object : Clock {
    override fun now() = start + testScheduler.currentTime.milliseconds
  }

  private fun repository(clock: Clock) = ForecastRepository(db, clock, HolidayCalendar(), Categoriser(db, null, clock))

  @Test
  fun todayTicksAtLondonMidnight() = runTest {
    repository(clockFrom(Instant.parse("2026-11-06T23:00:00Z"))).today().test {
      assertEquals(LocalDate(2026, 11, 6), awaitItem())
      testScheduler.advanceTimeBy(1.hours.inWholeMilliseconds + 1)
      assertEquals(LocalDate(2026, 11, 7), awaitItem())
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun todayTicksAtLondonMidnightAcrossTheClockChange() = runTest {
    repository(clockFrom(Instant.parse("2027-03-28T22:00:00Z"))).today().test {
      assertEquals(LocalDate(2027, 3, 28), awaitItem())
      testScheduler.advanceTimeBy(1.hours.inWholeMilliseconds + 1)
      assertEquals(LocalDate(2027, 3, 29), awaitItem())
      cancelAndIgnoreRemainingEvents()
    }
  }
}

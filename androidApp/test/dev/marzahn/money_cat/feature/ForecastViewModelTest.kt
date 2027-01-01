package dev.marzahn.money_cat.feature

import dev.marzahn.money_cat.data.db.ErrorType
import dev.marzahn.money_cat.data.repo.StaleState
import dev.marzahn.money_cat.data.sync.SkipReason
import dev.marzahn.money_cat.data.sync.SyncOutcome
import dev.marzahn.money_cat.feature.forecast.lowBalanceText
import dev.marzahn.money_cat.feature.forecast.refreshMessage
import dev.marzahn.money_cat.feature.forecast.staleText
import dev.marzahn.money_cat.logic.forecast.LowBalanceWarning
import dev.marzahn.money_cat.logic.model.Pence
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Instant
import kotlinx.datetime.LocalDate

class ForecastViewModelTest {
  private val lastSuccess = Instant.parse("2026-11-06T08:15:00Z")
  private val now = Instant.parse("2026-11-06T12:00:00Z")

  @Test
  fun staleBannerAfterARateLimitedSyncShowsTheNextUpdate() {
    val today = StaleState.LimitReached(Instant.parse("2026-11-06T20:30:00Z"), lastSuccess)
    assertEquals("Bank refresh limit reached, next update at 20:30. Last updated 08:15.", staleText(today, now))
    val tomorrow = StaleState.LimitReached(Instant.parse("2026-11-07T08:15:00Z"), lastSuccess)
    assertEquals("Bank refresh limit reached, next update tomorrow at 08:15. Last updated 08:15.", staleText(tomorrow, now))
  }

  @Test
  fun anOlderLastUpdateSaysWhichDay() {
    val tomorrow = Instant.parse("2026-11-07T12:00:00Z")
    assertEquals("Couldn't reach the bank. Last updated yesterday at 08:15.", staleText(StaleState.NetworkError(lastSuccess), tomorrow))
  }

  @Test
  fun aRefreshTooSoonSaysWhenTheNextOneIsPossible() {
    assertEquals(
      "Up to date: updated less than an hour ago. Refresh again from 13:47",
      refreshMessage(SyncOutcome.Skipped(SkipReason.RECENTLY_UPDATED, Instant.parse("2026-11-16T13:47:00Z"))),
    )
  }

  @Test
  fun lowBalanceBannerSaysWhenAndHowLow() {
    val warning = LowBalanceWarning(Pence.ZERO, LocalDate(2026, 11, 23), Pence(-16461), LocalDate(2026, 11, 25))
    assertEquals(
      "Your balance falls below £0.00 on Mon 23 Nov (in 7 days), lowest −£164.61 on Wed 25 Nov.",
      lowBalanceText(warning, LocalDate(2026, 11, 16)),
    )
    assertEquals(
      "Your balance is below £0.00 today, lowest −£164.61 on Wed 25 Nov.",
      lowBalanceText(warning.copy(from = LocalDate(2026, 11, 16)), LocalDate(2026, 11, 16)),
    )
  }

  @Test
  fun staleBannerAfterAFailedSync() {
    assertEquals("Couldn't reach the bank. Last updated 08:15.", staleText(StaleState.NetworkError(lastSuccess), now))
    assertEquals("Reconnect Lloyds. Last updated 08:15.", staleText(StaleState.Reconnect(lastSuccess), now))
  }

  @Test
  fun noBannerWhenFresh() {
    assertNull(staleText(StaleState.None(lastSuccess), now))
  }

  @Test
  fun refreshMessages() {
    assertEquals("Up to date", refreshMessage(SyncOutcome.Success(0, 3)))
    assertEquals("Bank refresh limit reached", refreshMessage(SyncOutcome.Skipped(SkipReason.DAILY_BUDGET)))
    assertEquals("Couldn't refresh: rate limited", refreshMessage(SyncOutcome.Failed(ErrorType.RATE_LIMITED)))
  }
}

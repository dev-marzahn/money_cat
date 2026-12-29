package dev.marzahn.money_cat.data.repo

import dev.marzahn.money_cat.data.db.ErrorType
import dev.marzahn.money_cat.data.db.SyncRunEntity
import dev.marzahn.money_cat.data.db.SyncRunOutcome
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

sealed interface StaleState {
  val lastSuccessAt: Instant?

  data class None(override val lastSuccessAt: Instant?) : StaleState

  data class NetworkError(override val lastSuccessAt: Instant?) : StaleState

  data class LimitReached(val nextAt: Instant, override val lastSuccessAt: Instant?) : StaleState

  data class Reconnect(override val lastSuccessAt: Instant?) : StaleState

  data class Old(override val lastSuccessAt: Instant?) : StaleState

  companion object {
    val OLD_AFTER = 12.hours

    fun of(
      latest: SyncRunEntity?,
      lastSuccessAt: Instant?,
      accessExpiresAt: Instant?,
      now: Instant,
      nextBudgetReset: Instant,
    ): StaleState {
      if (accessExpiresAt != null && accessExpiresAt <= now) return Reconnect(lastSuccessAt)
      when {
        latest == null -> Unit
        latest.outcome == SyncRunOutcome.SKIPPED && latest.note == "daily budget" ->
          return LimitReached(nextBudgetReset, lastSuccessAt)
        latest.outcome == SyncRunOutcome.FAILED -> when (latest.errorType) {
          ErrorType.NETWORK, ErrorType.HTTP, ErrorType.PARSE, null -> return NetworkError(lastSuccessAt)
          ErrorType.RATE_LIMITED -> {
            val reset = latest.rateLimitResetAt
            return LimitReached(if (reset != null && reset > nextBudgetReset) reset else nextBudgetReset, lastSuccessAt)
          }
          ErrorType.ACCESS_EXPIRED, ErrorType.UNAUTHORIZED -> return Reconnect(lastSuccessAt)
        }
        else -> Unit
      }
      if (lastSuccessAt == null || now - lastSuccessAt > OLD_AFTER) return Old(lastSuccessAt)
      return None(lastSuccessAt)
    }
  }
}

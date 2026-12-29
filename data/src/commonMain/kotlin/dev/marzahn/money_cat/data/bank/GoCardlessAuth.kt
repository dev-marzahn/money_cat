package dev.marzahn.money_cat.data.bank

import dev.marzahn.money_cat.data.secrets.SecretName
import dev.marzahn.money_cat.data.secrets.SecretStore
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

internal class GoCardlessAuth(
  private val secrets: SecretStore,
  private val clock: Clock,
  private val newPair: suspend (secretId: String, secretKey: String) -> BankResult<TokenPairDto>,
  private val refresh: suspend (refreshToken: String) -> BankResult<AccessTokenDto>,
) {
  @Serializable
  private data class StoredTokens(
    val access: String,
    val accessExpiresAt: Long,
    val refresh: String,
    val refreshExpiresAt: Long,
  )

  private val mutex = Mutex()

  suspend fun accessToken(): BankResult<String> = mutex.withLock {
    val stored = load()
    if (stored != null && stored.accessExpiresAt.isAfterMargin()) BankResult.Ok(stored.access) else renew(stored)
  }

  suspend fun afterRejection(rejected: String): BankResult<String> = mutex.withLock {
    val stored = load()
    if (stored != null && stored.access != rejected && stored.accessExpiresAt.isAfterMargin()) {
      BankResult.Ok(stored.access)
    } else {
      renew(stored?.copy(accessExpiresAt = 0))
    }
  }

  private suspend fun renew(stored: StoredTokens?): BankResult<String> {
    if (stored != null && stored.refreshExpiresAt.isAfterMargin()) {
      when (val result = refresh(stored.refresh)) {
        is BankResult.Ok -> {
          val renewed = stored.copy(access = result.value.access, accessExpiresAt = expiry(result.value.accessExpires))
          save(renewed)
          return BankResult.Ok(renewed.access)
        }
        BankResult.Unauthorized, is BankResult.Http -> Unit
        else -> return result.map { it.access }
      }
    }
    val id = secrets.get(SecretName.GOCARDLESS_SECRET_ID)
    val key = secrets.get(SecretName.GOCARDLESS_SECRET_KEY)
    if (id.isNullOrBlank() || key.isNullOrBlank()) return BankResult.Unauthorized
    return when (val result = newPair(id, key)) {
      is BankResult.Ok -> {
        val pair = result.value
        save(StoredTokens(pair.access, expiry(pair.accessExpires), pair.refresh, expiry(pair.refreshExpires)))
        BankResult.Ok(pair.access)
      }
      else -> result.map { it.access }
    }
  }

  private fun expiry(seconds: Long) = (clock.now() + seconds.seconds).toEpochMilliseconds()

  private fun Long.isAfterMargin() = Instant.fromEpochMilliseconds(this) > clock.now() + RENEW_MARGIN

  private suspend fun load(): StoredTokens? =
    secrets.get(SecretName.GOCARDLESS_TOKENS)?.let { runCatching { Json.decodeFromString<StoredTokens>(it) }.getOrNull() }

  private suspend fun save(tokens: StoredTokens) = secrets.set(SecretName.GOCARDLESS_TOKENS, Json.encodeToString(tokens))

  private companion object {
    val RENEW_MARGIN = 60.seconds
  }
}

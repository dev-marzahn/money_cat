package dev.marzahn.money_cat.data

import dev.marzahn.money_cat.data.secrets.SecretName
import dev.marzahn.money_cat.data.secrets.SecretStatus
import dev.marzahn.money_cat.data.secrets.SecretStore
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

class FakeSecretStore(initial: Map<SecretName, String> = emptyMap()) : SecretStore {
  val values = MutableStateFlow(initial)

  override suspend fun get(name: SecretName) = values.value[name]

  override suspend fun set(name: SecretName, value: String) {
    values.value += name to value
  }

  override suspend fun clear(name: SecretName) {
    values.value -= name
  }

  override fun status(name: SecretName): Flow<SecretStatus> =
    values.map { if (name in it) SecretStatus.PRESENT else SecretStatus.MISSING }
}

class FakeClock(var now: Instant = Instant.parse("2026-11-06T10:00:00Z")) : Clock {
  override fun now() = now

  fun advance(by: Duration) {
    now += by
  }
}

val SECRETS = mapOf(SecretName.GOCARDLESS_SECRET_ID to "id", SecretName.GOCARDLESS_SECRET_KEY to "key")

fun fixture(name: String): String =
  checkNotNull(FakeClock::class.java.getResource("/gocardless/$name")) { "fixture $name" }.readText()

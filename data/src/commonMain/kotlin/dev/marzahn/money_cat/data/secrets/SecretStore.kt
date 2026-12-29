package dev.marzahn.money_cat.data.secrets

import kotlinx.coroutines.flow.Flow

enum class SecretName { GOCARDLESS_SECRET_ID, GOCARDLESS_SECRET_KEY, JEV_API_KEY, GOCARDLESS_TOKENS }

enum class SecretStatus { PRESENT, MISSING, UNREADABLE }

interface SecretStore {
  suspend fun get(name: SecretName): String?

  suspend fun set(name: SecretName, value: String)

  suspend fun clear(name: SecretName)

  fun status(name: SecretName): Flow<SecretStatus>
}

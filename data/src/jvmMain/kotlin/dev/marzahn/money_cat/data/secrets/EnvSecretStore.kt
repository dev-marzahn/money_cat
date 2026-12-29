package dev.marzahn.money_cat.data.secrets

import java.io.File
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

class EnvSecretStore(dir: File = File(".")) : SecretStore {
  private val values = MutableStateFlow(load(dir))

  override suspend fun get(name: SecretName): String? = values.value[name]

  override suspend fun set(name: SecretName, value: String) {
    values.value += name to value
  }

  override suspend fun clear(name: SecretName) {
    values.value -= name
  }

  override fun status(name: SecretName): Flow<SecretStatus> =
    values.map { if (it[name].isNullOrEmpty()) SecretStatus.MISSING else SecretStatus.PRESENT }

  private companion object {
    fun load(dir: File): Map<SecretName, String> {
      val file = File(dir, ".env.local")
      val fromFile = if (file.exists()) parse(file.readLines()) else emptyMap()
      val names = listOf(SecretName.GOCARDLESS_SECRET_ID, SecretName.GOCARDLESS_SECRET_KEY, SecretName.JEV_API_KEY)
      return names.mapNotNull { name ->
        (System.getenv(name.name) ?: fromFile[name.name])?.takeIf { it.isNotBlank() }?.let { name to it }
      }.toMap()
    }

    fun parse(lines: List<String>): Map<String, String> = lines.map { it.trim() }
      .filter { it.isNotEmpty() && !it.startsWith("#") && "=" in it }
      .associate { it.substringBefore("=").trim() to it.substringAfter("=").trim().trim('"') }
  }
}

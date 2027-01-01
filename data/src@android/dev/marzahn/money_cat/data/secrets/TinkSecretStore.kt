package dev.marzahn.money_cat.data.secrets

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import com.google.crypto.tink.Aead
import com.google.crypto.tink.KeyTemplates
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.integration.android.AndroidKeysetManager
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.security.ProviderException
import kotlin.io.encoding.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

interface SecretKey {
  fun aead(): Aead

  fun delete()
}

class TinkSecretStore(private val dataStore: DataStore<Preferences>, private val key: SecretKey) : SecretStore {
  private val mutex = Mutex()
  private val cache = mutableMapOf<SecretName, String?>()
  private val statuses = MutableStateFlow<Map<SecretName, SecretStatus>>(emptyMap())
  private var aead: Aead? = null

  override suspend fun get(name: SecretName): String? = mutex.withLock {
    if (name !in cache) cache[name] = withContext(Dispatchers.IO) { read(name) }
    cache[name]
  }

  override suspend fun set(name: SecretName, value: String): Unit = mutex.withLock {
    cache[name] = value
    withContext(Dispatchers.IO) {
      val sealed = try {
        aead().encrypt(value.encodeToByteArray(), associatedData(name))
      } catch (_: GeneralSecurityException) {
        dropKey()
        null
      } catch (_: IOException) {
        dropKey()
        null
      }
      if (sealed != null) {
        try {
          dataStore.edit { it[prefKey(name)] = Base64.encode(sealed) }
        } catch (_: IOException) {
        }
      }
    }
    setStatus(name, SecretStatus.PRESENT)
  }

  override suspend fun clear(name: SecretName): Unit = mutex.withLock {
    cache[name] = null
    withContext(Dispatchers.IO) {
      try {
        dataStore.edit { it.remove(prefKey(name)) }
      } catch (_: IOException) {
      }
    }
    setStatus(name, SecretStatus.MISSING)
  }

  override fun status(name: SecretName): Flow<SecretStatus> {
    return statuses.map { it[name] ?: if (get(name) == null) SecretStatus.MISSING else SecretStatus.PRESENT }
  }

  private suspend fun read(name: SecretName): String? {
    val stored = try {
      dataStore.data.first()[prefKey(name)]
    } catch (_: IOException) {
      null
    } ?: return null
    val sealed = runCatching { Base64.decode(stored) }.getOrNull()
    val keyAead = try {
      aead()
    } catch (_: GeneralSecurityException) {
      clearAll()
      return null
    } catch (_: IOException) {
      clearAll()
      return null
    }
    val plain = sealed?.let { runCatching { keyAead.decrypt(it, associatedData(name)) }.getOrNull() }
    if (plain == null) {
      dataStore.edit { it.remove(prefKey(name)) }
      setStatus(name, SecretStatus.UNREADABLE)
      return null
    }
    return plain.decodeToString()
  }

  private fun aead(): Aead = aead ?: key.aead().also { aead = it }

  private fun dropKey() {
    aead = null
    val _ = runCatching { key.delete() }
  }

  private suspend fun clearAll() {
    dropKey()
    try {
      dataStore.edit { it.clear() }
    } catch (_: IOException) {
    }
    SecretName.entries.forEach {
      cache[it] = null
      setStatus(it, SecretStatus.UNREADABLE)
    }
  }

  private fun setStatus(name: SecretName, status: SecretStatus) {
    statuses.value += name to status
  }

  companion object {
    private fun prefKey(name: SecretName) = stringPreferencesKey(name.name)

    private fun associatedData(name: SecretName) = "dev.marzahn.money_cat/${name.name}".encodeToByteArray()

    fun create(context: Context): TinkSecretStore = TinkSecretStore(
      PreferenceDataStoreFactory.create(ReplaceFileCorruptionHandler { emptyPreferences() }) {
        context.preferencesDataStoreFile("secrets")
      },
      KeystoreSecretKey(context.applicationContext),
    )
  }
}

class KeystoreSecretKey(private val context: Context) : SecretKey {
  override fun aead(): Aead = try {
    AeadConfig.register()
    AndroidKeysetManager.Builder()
      .withSharedPref(context, KEYSET_NAME, PREFS_FILE)
      .withKeyTemplate(KeyTemplates.get("AES256_GCM"))
      .withMasterKeyUri("android-keystore://$MASTER_KEY_ALIAS")
      .build()
      .keysetHandle
      .getPrimitive(RegistryConfiguration.get(), Aead::class.java)
  } catch (e: ProviderException) {
    throw GeneralSecurityException(e)
  }

  override fun delete() {
    context.deleteSharedPreferences(PREFS_FILE)
    KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.deleteEntry(MASTER_KEY_ALIAS)
  }

  private companion object {
    const val PREFS_FILE = "money_cat_keyset"
    const val KEYSET_NAME = "keyset"
    const val MASTER_KEY_ALIAS = "money_cat_key"
  }
}

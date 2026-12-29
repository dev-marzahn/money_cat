package dev.marzahn.money_cat.data.di

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import dev.marzahn.money_cat.data.db.databaseBuilder
import dev.marzahn.money_cat.data.secrets.EnvSecretStore
import dev.marzahn.money_cat.data.secrets.SecretStore
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp
import java.io.File
import org.koin.dsl.module

fun jvmPlatformModule(dbPath: String, extraConfig: HttpClientConfig<*>.() -> Unit = {}) = module {
  single<SecretStore> { EnvSecretStore() }
  single { databaseBuilder(dbPath) }
  single<DataStore<Preferences>> {
    PreferenceDataStoreFactory.create { File(File(dbPath).absoluteFile.parentFile, "money_cat.preferences_pb") }
  }
  single<HttpClientEngine> { OkHttp.create() }
  single { HttpExtraConfig(extraConfig) }
}

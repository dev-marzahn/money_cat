package dev.marzahn.money_cat.data.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import dev.marzahn.money_cat.data.db.databaseBuilder
import dev.marzahn.money_cat.data.secrets.SecretStore
import dev.marzahn.money_cat.data.secrets.TinkSecretStore
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp
import org.koin.dsl.module

fun androidPlatformModule(context: Context) = module {
  single<SecretStore> { TinkSecretStore.create(context) }
  single { databaseBuilder(context) }
  single<DataStore<Preferences>> {
    PreferenceDataStoreFactory.create { context.preferencesDataStoreFile("money_cat") }
  }
  single<HttpClientEngine> { OkHttp.create() }
}

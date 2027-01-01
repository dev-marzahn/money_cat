package dev.marzahn.money_cat.di

import dev.marzahn.money_cat.AppStart
import dev.marzahn.money_cat.LoadDemoDataOnStart
import dev.marzahn.money_cat.demo.demoDataModule
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp
import java.io.IOException
import org.koin.dsl.module

val buildTypeModule = module {
  includes(demoDataModule)
  single<AppStart> { LoadDemoDataOnStart(db = get(), demoData = get(), suggestions = get(), contracts = get()) }
  single<HttpClientEngine> { offlineEngine() }
}

private fun offlineEngine() = OkHttp.create {
  addInterceptor { throw IOException("The smoke build sends no requests") }
}

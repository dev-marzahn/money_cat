package dev.marzahn.money_cat.demo

import org.koin.dsl.module

val demoDataModule = module {
  single { DemoData(get(), get(), get(), get(), get()) }
}

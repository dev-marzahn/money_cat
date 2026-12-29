package dev.marzahn.money_cat.di

import dev.marzahn.money_cat.demo.DemoData
import dev.marzahn.money_cat.demo.demoDataModule
import dev.marzahn.money_cat.dev.DeveloperTools
import org.koin.dsl.module

val buildTypeModule = module {
  includes(demoDataModule)
  single { DeveloperTools(get<DemoData>()::load) }
}

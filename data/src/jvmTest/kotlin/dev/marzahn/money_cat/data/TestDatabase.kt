package dev.marzahn.money_cat.data

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import dev.marzahn.money_cat.data.db.MoneyCatDatabase
import dev.marzahn.money_cat.data.db.SeedCallback
import kotlinx.coroutines.Dispatchers

fun inMemoryDatabase(): MoneyCatDatabase = Room.inMemoryDatabaseBuilder<MoneyCatDatabase>()
  .setDriver(BundledSQLiteDriver())
  .setQueryCoroutineContext(Dispatchers.IO)
  .addCallback(SeedCallback)
  .build()

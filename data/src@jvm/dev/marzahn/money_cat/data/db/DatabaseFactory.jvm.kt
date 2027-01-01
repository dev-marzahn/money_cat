package dev.marzahn.money_cat.data.db

import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO

fun databaseBuilder(path: String): RoomDatabase.Builder<MoneyCatDatabase> {
  File(path).absoluteFile.parentFile?.mkdirs()
  return Room.databaseBuilder<MoneyCatDatabase>(path)
    .setDriver(BundledSQLiteDriver())
    .setQueryCoroutineContext(Dispatchers.IO)
    .addMigrations(*MIGRATIONS)
    .addCallback(SeedCallback)
}

package dev.marzahn.money_cat.data.db

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO

fun databaseBuilder(context: Context): RoomDatabase.Builder<MoneyCatDatabase> {
  val app = context.applicationContext
  return Room.databaseBuilder<MoneyCatDatabase>(app, app.getDatabasePath(DATABASE_FILE).absolutePath)
    .setDriver(BundledSQLiteDriver())
    .setQueryCoroutineContext(Dispatchers.IO)
    .addMigrations(*MIGRATIONS)
    .addCallback(SeedCallback)
}

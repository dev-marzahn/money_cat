package dev.marzahn.money_cat.data

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import dev.marzahn.money_cat.data.db.MoneyCatDatabase
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test

class MigrationTest {
  private val dir = Files.createTempDirectory("migration")

  private val helper = MigrationTestHelper(
    schemaDirectoryPath = Path.of(checkNotNull(System.getProperty("room.schemaLocation"))),
    databasePath = dir.resolve("test.db"),
    driver = BundledSQLiteDriver(),
    databaseClass = MoneyCatDatabase::class,
  )

  @Test
  fun version1CreatesAndOpens() {
    helper.createDatabase(1).close()
  }
}

package dev.marzahn.money_cat.data

import dev.marzahn.money_cat.data.db.AccountEntity
import dev.marzahn.money_cat.data.db.BankTransactionEntity
import dev.marzahn.money_cat.data.db.CategorySource
import dev.marzahn.money_cat.data.db.PendingTransactionEntity
import dev.marzahn.money_cat.data.db.SEED_CATEGORIES
import dev.marzahn.money_cat.data.db.SyncRunEntity
import dev.marzahn.money_cat.data.db.SyncRunOutcome
import dev.marzahn.money_cat.data.db.SyncTrigger
import dev.marzahn.money_cat.data.db.databaseBuilder
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate

class DaosTest {
  private val db = inMemoryDatabase()

  @AfterTest
  fun close() = db.close()

  private suspend fun account() = db.accountDao().insert(
    AccountEntity(
      displayName = "Main", sortCode = null, accountNumber = null, providerAccountId = "acc", agreementId = "a",
      requisitionId = "r", accessExpiresAt = Instant.parse("2027-01-01T00:00:00Z"), cashAccountType = null,
    ),
  )

  @Test
  fun updatingBankColumnsKeepsTheCategoryAndReviewFlag() = runTest {
    val accountId = account()
    val dao = db.transactionDao()
    val categoryId = db.categoryDao().categories().first().id
    val id = dao.insertBooked(
      BankTransactionEntity(
        accountId = accountId, providerId = "p", bookingDate = LocalDate(2026, 1, 1), valueDate = null,
        amountPence = -100, counterpartyRaw = "X", reference = null, merchantCategoryCode = null, cleanedText = "X",
      ),
    )
    dao.setCategory(id, categoryId, CategorySource.USER, needsReview = true)
    dao.updateBankColumns(id, LocalDate(2026, 1, 2), null, -150, "Y", "ref", null, "Y")
    val row = dao.findBookedByProviderId(accountId, "p")!!
    assertEquals(-150, row.amountPence)
    assertEquals(categoryId, row.categoryId)
    assertEquals(CategorySource.USER, row.categorySource)
    assertEquals(true, row.categoryNeedsReview)
  }

  @Test
  fun replacePendingRollsBackOnError() = runTest {
    val accountId = account()
    val dao = db.transactionDao()
    fun pending(key: String) = PendingTransactionEntity(accountId, key, LocalDate(2026, 1, 1), -100, "X", null, "X")
    dao.replacePending(accountId, listOf(pending("a")))
    assertFailsWith<Exception> { dao.replacePending(accountId, listOf(pending("b"), pending("b"))) }
    assertEquals(listOf("a"), dao.pending(accountId).map { it.pendingKey })
  }

  @Test
  fun pruningKeepsTheLatest200Runs() = runTest {
    val dao = db.syncRunDao()
    val start = Instant.parse("2026-01-01T00:00:00Z")
    repeat(205) {
      dao.insert(SyncRunEntity(startedAt = start + it.minutes, finishedAt = start + it.minutes, trigger = SyncTrigger.MANUAL, outcome = SyncRunOutcome.SUCCESS))
    }
    dao.pruneSyncRuns()
    assertEquals(200, dao.count())
    assertEquals(start + 204.minutes, dao.latest()!!.startedAt)
  }

  @Test
  fun freshDatabaseFromTheRealBuilderHasTheSeedCategories() = runTest {
    val dir = Files.createTempDirectory("money_cat")
    val real = databaseBuilder(dir.resolve("money_cat.db").toString()).build()
    try {
      assertEquals(SEED_CATEGORIES.map { it.first }.sorted(), real.categoryDao().categories().map { it.name }.sorted())
    } finally {
      real.close()
    }
  }
}

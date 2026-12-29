package dev.marzahn.money_cat.data

import dev.marzahn.money_cat.data.ai.Categoriser
import dev.marzahn.money_cat.data.ai.JevChoice
import dev.marzahn.money_cat.data.db.AccountEntity
import dev.marzahn.money_cat.data.db.BankTransactionEntity
import dev.marzahn.money_cat.data.db.CategoryGuessEntity
import dev.marzahn.money_cat.data.db.CategoryRuleEntity
import dev.marzahn.money_cat.data.db.CategorySource
import dev.marzahn.money_cat.logic.model.Direction
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate

class CategoriserTest {
  private val db = inMemoryDatabase()
  private val clock = FakeClock()
  private val jev = FakeJev()
  private val categoriser = Categoriser(db, jev, clock)

  @AfterTest
  fun close() = db.close()

  private suspend fun categoryId(name: String) = db.categoryDao().categories().first { it.name == name }.id

  private suspend fun insert(text: String, count: Int = 1, pence: Long = -500): List<Long> {
    val accountId = db.accountDao().current()?.id ?: db.accountDao().insert(
      AccountEntity(displayName = "M", sortCode = null, accountNumber = null, providerAccountId = "a", agreementId = "a", requisitionId = "r", accessExpiresAt = Instant.parse("2027-01-01T00:00:00Z"), cashAccountType = null),
    )
    return (1..count).map {
      db.transactionDao().insertBooked(
        BankTransactionEntity(accountId = accountId, providerId = "$text-$it-${System.nanoTime()}", bookingDate = LocalDate(2026, 10, 1), valueDate = null, amountPence = pence, counterpartyRaw = text, reference = null, merchantCategoryCode = null, cleanedText = text),
      )
    }
  }

  private suspend fun row(id: Long) = db.transactionDao().byIds(listOf(id)).single()

  @Test
  fun ruleBeatsGuessAndGuessBeatsJev() = runTest {
    val groceries = categoryId("Groceries")
    val eatingOut = categoryId("Eating out")
    db.categoryDao().insertCategoryRule(CategoryRuleEntity(pattern = "TESCO", categoryId = groceries))
    db.categoryDao().upsertGuess(CategoryGuessEntity("TESCO STORES", Direction.OUT, eatingOut, 0.9, clock.now()))
    db.categoryDao().upsertGuess(CategoryGuessEntity("PRET", Direction.OUT, eatingOut, 0.9, clock.now()))
    val (tesco) = insert("TESCO STORES")
    val (pret) = insert("PRET")
    categoriser.categoriseAll()
    assertEquals(groceries, row(tesco).categoryId)
    assertEquals(CategorySource.RULE, row(tesco).categorySource)
    assertEquals(eatingOut, row(pret).categoryId)
    assertEquals(0, jev.chooseCalls)
  }

  @Test
  fun oneJevCallForThreeHundredIdenticalTexts() = runTest {
    val transport = categoryId("Transport")
    jev.choose = { _, _ -> JevChoice(transport.toString(), 0.95) }
    val ids = insert("TFL TRAVEL", count = 300)
    categoriser.categoriseAll()
    assertEquals(1, jev.chooseCalls)
    assertEquals(setOf(transport), ids.map { row(it).categoryId }.toSet())
  }

  @Test
  fun lowConfidenceIsFlaggedForReview() = runTest {
    jev.choose = { options, _ -> JevChoice(options.first().id, 0.5) }
    val (id) = insert("MYSTERY LTD")
    categoriser.categoriseAll()
    assertEquals(true, row(id).categoryNeedsReview)
    assertEquals(CategorySource.JEV, row(id).categorySource)
  }

  @Test
  fun offListAnswerIsIgnored() = runTest {
    jev.choose = { _, _ -> JevChoice("999999", 0.99) }
    val (id) = insert("MYSTERY LTD")
    categoriser.categoriseAll()
    assertEquals(CategorySource.NONE, row(id).categorySource)
  }

  @Test
  fun transactionsLeftByAJevErrorAreCategorisedNextRun() = runTest {
    val (id) = insert("NEW SHOP")
    categoriser.categoriseAll()
    assertEquals(CategorySource.NONE, row(id).categorySource)
    val shopping = categoryId("Shopping")
    jev.choose = { _, _ -> JevChoice(shopping.toString(), 0.9) }
    categoriser.categoriseAll()
    assertEquals(shopping, row(id).categoryId)
  }

  @Test
  fun pendingTransactionsUseRulesAndGuessesOnly() = runTest {
    val groceries = categoryId("Groceries")
    val rules = listOf(CategoryRuleEntity(1, "ALDI", groceries))
    val guesses = listOf(CategoryGuessEntity("LIDL", Direction.OUT, groceries, 0.9, clock.now()))
    assertEquals(groceries, categoriser.categoryForPending("ALDI STORES", Direction.OUT, rules, guesses))
    assertEquals(groceries, categoriser.categoryForPending("LIDL", Direction.OUT, rules, guesses))
    assertEquals(null, categoriser.categoryForPending("UNKNOWN", Direction.OUT, rules, guesses))
    assertEquals(0, jev.chooseCalls)
  }
}

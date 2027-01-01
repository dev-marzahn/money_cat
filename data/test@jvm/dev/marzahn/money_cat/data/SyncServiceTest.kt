package dev.marzahn.money_cat.data

import dev.marzahn.money_cat.data.FakeBank.Companion.tx
import dev.marzahn.money_cat.data.ai.Categoriser
import dev.marzahn.money_cat.data.bank.BankResult
import dev.marzahn.money_cat.data.bank.RemoteTransactions
import dev.marzahn.money_cat.data.db.AccountEntity
import dev.marzahn.money_cat.data.db.ErrorType
import dev.marzahn.money_cat.data.db.SyncRunOutcome
import dev.marzahn.money_cat.data.db.SyncTrigger
import dev.marzahn.money_cat.data.repo.ContractRepository
import dev.marzahn.money_cat.data.repo.SuggestionStore
import dev.marzahn.money_cat.data.sync.RefreshStatus
import dev.marzahn.money_cat.data.sync.SkipReason
import dev.marzahn.money_cat.data.sync.SyncOutcome
import dev.marzahn.money_cat.data.sync.SyncService
import dev.marzahn.money_cat.data.sync.budgetResetAt
import dev.marzahn.money_cat.logic.model.LinkSource
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import dev.marzahn.money_cat.data.bank.RateLimit
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate

class SyncServiceTest {
  private val db = inMemoryDatabase()
  private val bank = FakeBank()
  private val clock = FakeClock()
  private val suggestions = SuggestionStore(db)
  private val sync = SyncService(db, bank, clock, Categoriser(db, null, clock), suggestions)
  private val contracts = ContractRepository(db, suggestions, clock)

  @AfterTest
  fun close() = db.close()

  private suspend fun connect() {
    db.accountDao().insert(
      AccountEntity(
        displayName = "Main", sortCode = "309457", accountNumber = "12345678", providerAccountId = "acc",
        agreementId = "agr", requisitionId = "req", accessExpiresAt = Instant.parse("2027-02-01T00:00:00Z"),
        cashAccountType = "CACC",
      ),
    )
  }

  private fun d(m: Int, day: Int) = LocalDate(2026, m, day)

  @Test
  fun noAccountIsSkipped() = runTest {
    assertEquals(SyncOutcome.Skipped(SkipReason.NO_ACCOUNT), sync.sync(SyncTrigger.MANUAL))
  }

  @Test
  fun failedTransactionsFetchWritesOnlyTheSyncRun() = runTest {
    connect()
    bank.transactions = BankResult.Network(RuntimeException("offline"))
    assertEquals(SyncOutcome.Failed(ErrorType.NETWORK), sync.sync(SyncTrigger.MANUAL))
    assertEquals(emptyList(), db.accountDao().balances(1))
    val run = db.syncRunDao().latest()!!
    assertEquals(SyncRunOutcome.FAILED, run.outcome)
    assertEquals(1, run.balancesCalls)
    assertEquals(1, run.transactionsCalls)
  }

  @Test
  fun overlappingFetchCreatesNoDuplicatesAndRefetchesFromAWeekBefore() = runTest {
    connect()
    bank.transactions = BankResult.Ok(RemoteTransactions(listOf(tx("a", d(10, 1), -500, "TESCO"), tx("b", d(10, 3), -700, "ALDI")), emptyList()))
    assertEquals(SyncOutcome.Success(2, 0), sync.sync(SyncTrigger.FIRST))
    bank.transactions = BankResult.Ok(RemoteTransactions(listOf(tx("b", d(10, 3), -700, "ALDI"), tx("c", d(10, 5), -900, "LIDL")), emptyList()))
    clock.advance(2.hours)
    assertEquals(SyncOutcome.Success(1, 1), sync.sync(SyncTrigger.MANUAL))
    assertEquals(3, db.transactionDao().allBooked().size)
    assertEquals(listOf(null, d(9, 26)), bank.transactionCalls)
  }

  @Test
  fun twoIdenticalPurchasesWithoutIdsStayTwoTransactions() = runTest {
    connect()
    val coffee = tx(null, d(10, 1), -320, "PRET")
    bank.transactions = BankResult.Ok(RemoteTransactions(listOf(coffee, coffee, tx(null, d(10, 2), -320, "PRET")), emptyList()))
    sync.sync(SyncTrigger.FIRST)
    sync.sync(SyncTrigger.MANUAL)
    assertEquals(3, db.transactionDao().allBooked().size)
  }

  @Test
  fun pendingIsReplacedOnEachSync() = runTest {
    connect()
    bank.transactions = BankResult.Ok(RemoteTransactions(emptyList(), listOf(tx(null, d(11, 5), -1000, "BURGERS"))))
    sync.sync(SyncTrigger.FIRST)
    assertEquals(listOf("pending:0"), db.transactionDao().pending(1).map { it.pendingKey })
    bank.transactions = BankResult.Ok(RemoteTransactions(emptyList(), emptyList()))
    clock.advance(2.hours)
    sync.sync(SyncTrigger.MANUAL)
    assertEquals(emptyList(), db.transactionDao().pending(1))
  }

  @Test
  fun aPaymentThatBooksIsLinkedInTheSameSync() = runTest {
    connect()
    val history = listOf(tx("1", d(8, 10), -1099, "NETFLIX"), tx("2", d(9, 10), -1099, "NETFLIX"))
    bank.transactions = BankResult.Ok(RemoteTransactions(history, emptyList()))
    clock.now = Instant.parse("2026-09-11T10:00:00Z")
    sync.sync(SyncTrigger.FIRST)
    val suggestion = suggestions.all().single()
    contracts.acceptSuggestion(suggestion.id)
    bank.transactions = BankResult.Ok(RemoteTransactions(history + tx("3", d(10, 10), -1099, "NETFLIX"), emptyList()))
    clock.now = Instant.parse("2026-10-11T10:00:00Z")
    sync.sync(SyncTrigger.MANUAL)
    val links = db.linkDao().linked()
    assertEquals(3, links.size)
    assertEquals(LinkSource.AUTO, links.last().source)
    assertEquals(emptyList(), suggestions.all())
  }

  @Test
  fun dailyBudgetStopsAFourthScheduledCall() = runTest {
    connect()
    repeat(3) {
      assertEquals(SyncOutcome.Success(0, 0), sync.sync(SyncTrigger.SCHEDULED))
      clock.advance(2.hours)
    }
    assertEquals(SyncOutcome.Skipped(SkipReason.DAILY_BUDGET), sync.sync(SyncTrigger.SCHEDULED))
    assertEquals(SyncOutcome.Success(0, 0), sync.sync(SyncTrigger.MANUAL))
    clock.advance(2.hours)
    assertEquals(SyncOutcome.Skipped(SkipReason.DAILY_BUDGET), sync.sync(SyncTrigger.MANUAL))
  }

  @Test
  fun aRefreshWithinAnHourOfTheLastUpdateMakesNoBankCall() = runTest {
    connect()
    assertEquals(SyncOutcome.Success(0, 0), sync.sync(SyncTrigger.MANUAL))
    val updatedAt = clock.now
    clock.advance(10.minutes)
    assertEquals(SyncOutcome.Skipped(SkipReason.RECENTLY_UPDATED, updatedAt + 1.hours), sync.sync(SyncTrigger.MANUAL))
    assertEquals(1, sync.callsInWindow().balances)
    clock.advance(50.minutes)
    assertEquals(SyncOutcome.Success(0, 0), sync.sync(SyncTrigger.MANUAL))
  }

  @Test
  fun refreshStatusSaysWhatsLeftAndWhenARefreshIsPossible() = runTest {
    connect()
    assertEquals(RefreshStatus(4, null, null), sync.refreshStatus())
    bank.transactions = BankResult.Ok(RemoteTransactions(emptyList(), emptyList()), RateLimit(remaining = 1, resetAt = clock.now + 20.hours))
    sync.sync(SyncTrigger.MANUAL)
    val updated = clock.now
    clock.advance(10.minutes)
    assertEquals(RefreshStatus(1, updated, updated + 1.hours), sync.refreshStatus())
    clock.advance(1.hours)
    assertEquals(RefreshStatus(1, updated, null), sync.refreshStatus())
  }

  @Test
  fun theBanksOwnCounterKeepsTheLastCallForTheUser() = runTest {
    connect()
    bank.transactions = BankResult.Ok(RemoteTransactions(emptyList(), emptyList()), RateLimit(remaining = 1, resetAt = clock.now + 20.hours))
    sync.sync(SyncTrigger.MANUAL)
    clock.advance(2.hours)
    assertEquals(SyncOutcome.Skipped(SkipReason.DAILY_BUDGET), sync.sync(SyncTrigger.SCHEDULED))
    assertEquals(SyncOutcome.Success(0, 0), sync.sync(SyncTrigger.MANUAL))
  }

  @Test
  fun callsThatNeverReachedTheBankDoNotCount() = runTest {
    connect()
    bank.balances = BankResult.Unauthorized
    repeat(5) { sync.sync(SyncTrigger.MANUAL) }
    assertEquals(0, sync.callsInWindow().balances)
    bank.balances = BankResult.Ok(emptyList())
    assertEquals(SyncOutcome.Success(0, 0), sync.sync(SyncTrigger.MANUAL))
  }

  @Test
  fun theBudgetCountsTheLast24HoursNotTheLondonDay() = runTest {
    connect()
    clock.now = Instant.parse("2026-11-06T20:00:00Z")
    repeat(4) {
      assertEquals(SyncOutcome.Success(0, 0), sync.sync(SyncTrigger.MANUAL))
      clock.advance(1.hours)
    }
    assertEquals(SyncOutcome.Skipped(SkipReason.DAILY_BUDGET), sync.sync(SyncTrigger.MANUAL))
    assertEquals(Instant.parse("2026-11-07T20:00:00Z"), budgetResetAt(db.syncRunDao().observeRecent().first(), clock.now()))
    clock.now = Instant.parse("2026-11-07T20:00:01Z")
    assertEquals(SyncOutcome.Success(0, 0), sync.sync(SyncTrigger.MANUAL))
  }
}

package dev.marzahn.money_cat.data

import dev.marzahn.money_cat.data.FakeBank.Companion.tx
import dev.marzahn.money_cat.data.ai.Categoriser
import dev.marzahn.money_cat.data.ai.MatchResolver
import dev.marzahn.money_cat.data.bank.BankResult
import dev.marzahn.money_cat.data.bank.RemoteTransactions
import dev.marzahn.money_cat.data.db.AccountEntity
import dev.marzahn.money_cat.data.db.SyncTrigger
import dev.marzahn.money_cat.data.repo.ContractRepository
import dev.marzahn.money_cat.data.repo.SuggestionStore
import dev.marzahn.money_cat.data.sync.SyncService
import dev.marzahn.money_cat.logic.calendar.HolidayCalendar
import dev.marzahn.money_cat.logic.model.LinkSource
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate

class MatchResolverTest {
  private val db = inMemoryDatabase()
  private val clock = FakeClock()
  private val bank = FakeBank()
  private val jev = FakeJev()
  private val suggestions = SuggestionStore(db)
  private val sync = SyncService(db, bank, clock, Categoriser(db, null, clock), suggestions)
  private val resolver = MatchResolver(db, jev, HolidayCalendar())

  @AfterTest
  fun close() = db.close()

  private suspend fun setUp() {
    db.accountDao().insert(
      AccountEntity(displayName = "M", sortCode = null, accountNumber = null, providerAccountId = "a", agreementId = "a", requisitionId = "r", accessExpiresAt = Instant.parse("2027-06-01T00:00:00Z"), cashAccountType = null),
    )
    val history = listOf(tx("1", LocalDate(2026, 8, 10), -1099, "NETFLIX"), tx("2", LocalDate(2026, 9, 10), -1099, "NETFLIX"))
    bank.transactions = BankResult.Ok(RemoteTransactions(history, emptyList()))
    clock.now = Instant.parse("2026-09-11T10:00:00Z")
    sync.sync(SyncTrigger.FIRST)
    ContractRepository(db, suggestions, clock).acceptSuggestion(suggestions.all().single().id)
    bank.transactions = BankResult.Ok(RemoteTransactions(history + tx("3", LocalDate(2026, 10, 10), -1599, "NETFLIX"), emptyList()))
    clock.now = Instant.parse("2026-10-11T10:00:00Z")
    sync.sync(SyncTrigger.MANUAL)
  }

  @Test
  fun confidentYesCreatesAJevLink() = runTest {
    setUp()
    jev.yesNo = { 0.9 }
    assertEquals(1, resolver.resolve())
    assertEquals(LinkSource.JEV, db.linkDao().linked().last().source)
  }

  @Test
  fun noIsStoredAndNotAskedAgain() = runTest {
    setUp()
    jev.yesNo = { 0.05 }
    resolver.resolve()
    assertEquals(1, db.linkDao().rejections().size)
    resolver.resolve()
    assertEquals(1, jev.yesNoCalls)
  }

  @Test
  fun jevErrorStoresNothing() = runTest {
    setUp()
    jev.yesNo = { null }
    resolver.resolve()
    assertEquals(2, db.linkDao().linked().size)
    assertEquals(0, db.linkDao().rejections().size)
    resolver.resolve()
    assertEquals(2, jev.yesNoCalls)
  }
}

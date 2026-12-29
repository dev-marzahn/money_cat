package dev.marzahn.money_cat.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import dev.marzahn.money_cat.data.FakeBank.Companion.tx
import dev.marzahn.money_cat.data.ai.Categoriser
import dev.marzahn.money_cat.data.bank.BankResult
import dev.marzahn.money_cat.data.bank.ConnectionResult
import dev.marzahn.money_cat.data.bank.RemoteAccount
import dev.marzahn.money_cat.data.bank.RemoteTransactions
import dev.marzahn.money_cat.data.bank.SANDBOX_INSTITUTION_ID
import dev.marzahn.money_cat.data.db.CategorySource
import dev.marzahn.money_cat.data.db.SyncTrigger
import dev.marzahn.money_cat.data.repo.ContractRepository
import dev.marzahn.money_cat.data.repo.ForecastRepository
import dev.marzahn.money_cat.data.repo.SuggestionStore
import dev.marzahn.money_cat.data.repo.TransactionRepository
import dev.marzahn.money_cat.data.sync.ConnectionService
import dev.marzahn.money_cat.data.sync.SyncService
import dev.marzahn.money_cat.logic.calendar.HolidayCalendar
import dev.marzahn.money_cat.logic.forecast.RowKind
import dev.marzahn.money_cat.logic.model.CategoryId
import dev.marzahn.money_cat.logic.model.ContractId
import dev.marzahn.money_cat.logic.model.Frequency
import dev.marzahn.money_cat.logic.model.Pence
import dev.marzahn.money_cat.logic.model.TransactionId
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import dev.marzahn.money_cat.data.repo.PlannedPaymentRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate

class RepositoriesTest {
  private val db = inMemoryDatabase()
  private val clock = FakeClock(Instant.parse("2026-11-08T10:00:00Z"))
  private val bank = object : dev.marzahn.money_cat.data.bank.BankDataSource by FakeBank() {
    val delegate = FakeBank()

    override suspend fun completeConnection(
      requisitionId: String,
      agreementId: String,
      accessValidForDays: Int,
      onDetailsCall: () -> Unit,
    ): BankResult<ConnectionResult> {
      onDetailsCall()
      val account = RemoteAccount("acc", "Classic", "309457", "12345678", "CACC")
      return BankResult.Ok(ConnectionResult(listOf(account), clock.now() + 90.days, agreementId, 1))
    }

    override suspend fun balances(accountId: String, currency: String) = delegate.balances(accountId, currency)

    override suspend fun transactions(accountId: String, from: LocalDate?, to: LocalDate?, currency: String) =
      delegate.transactions(accountId, from, to, currency)
  }
  private val suggestions = SuggestionStore(db)
  private val sync = SyncService(db, bank, clock, Categoriser(db, null, clock), suggestions)
  private val contracts = ContractRepository(db, suggestions, clock)
  private val prefs = PreferenceDataStoreFactory.create { Files.createTempDirectory("prefs").resolve("p.preferences_pb").toFile() }
  private val connection = ConnectionService(bank, db, prefs, sync, clock)

  @AfterTest
  fun close() = db.close()

  private suspend fun connectAndSync(vararg txs: dev.marzahn.money_cat.data.bank.RemoteTransaction) {
    bank.delegate.transactions = BankResult.Ok(RemoteTransactions(txs.toList(), emptyList()))
    connection.start(SANDBOX_INSTITUTION_ID, "moneycat://app")
    val ref = prefs.data.first().asMap().entries.first { it.key.name == "connect_reference" }.value as String
    val accounts = assertIs<BankResult.Ok<List<RemoteAccount>>>(connection.complete(ref)).value
    connection.choose(accounts.single())
  }

  @Test
  fun mismatchingRefIsIgnoredAndMatchingRefCompletes() = runTest {
    connection.start(SANDBOX_INSTITUTION_ID, "moneycat://app")
    assertNull(connection.complete("not-the-reference"))
    assertNull(db.accountDao().current())
    connectAndSync()
    assertEquals("309457", db.accountDao().current()?.sortCode)
    assertEquals(1, db.syncRunDao().callsSince(Instant.DISTANT_PAST).details)
  }

  @Test
  fun reconnectingLinksToTheStoredAccountBySortCodeAndNumber() = runTest {
    connectAndSync()
    val first = db.accountDao().current()!!.id
    connectAndSync()
    assertEquals(first, db.accountDao().current()!!.id)
  }

  @Test
  fun acceptingASuggestionLinksItsPaymentsAndDismissingRemembersIt() = runTest {
    connectAndSync(
      tx("1", LocalDate(2026, 9, 10), -1099, "NETFLIX"), tx("2", LocalDate(2026, 10, 10), -1099, "NETFLIX"),
      tx("3", LocalDate(2026, 9, 1), -999, "SPOTIFY"), tx("4", LocalDate(2026, 10, 1), -999, "SPOTIFY"),
    )
    val (netflix, spotify) = suggestions.all().sortedBy { it.suggestion.contract.name }
    contracts.acceptSuggestion(netflix.id)
    contracts.dismissSuggestion(spotify.id)
    assertEquals(2, db.linkDao().linked().size)
    assertEquals(emptyList(), suggestions.replaceFromDetection(HolidayCalendar(), LocalDate(2026, 10, 20)))
  }

  @Test
  fun changingTheFrequencyCountsFromTheLatestPayment() = runTest {
    connectAndSync(tx("1", LocalDate(2026, 9, 1), -80000, "LANDLORD"), tx("2", LocalDate(2026, 10, 1), -80000, "LANDLORD"))
    contracts.acceptSuggestion(suggestions.all().single().id)
    val part = contracts.all().single().parts.single()
    contracts.setFrequency(part.id, Frequency.QUARTERLY)
    val forecast = ForecastRepository(db, clock, HolidayCalendar(), Categoriser(db, null, clock)).once()
    val dates = forecast.days.filter { day -> day.rows.any { it.provenance.partId == part.id } }.map { it.date }
    assertEquals(LocalDate(2027, 1, 4), dates.first())
    assertEquals(LocalDate(2027, 4, 1), dates[1])
  }

  @Test
  fun createFromTransactionsLinksThemAndLeavesNoPastOverdue() = runTest {
    connectAndSync(tx("1", LocalDate(2026, 10, 3), -4500, "GYM"), tx("2", LocalDate(2026, 11, 3), -4500, "GYM"))
    val ids = db.transactionDao().allBooked().map { TransactionId(it.id) }
    contracts.createFromTransactions(ids)
    assertEquals(2, db.linkDao().linked().size)
    val forecast = ForecastRepository(db, clock, HolidayCalendar(), Categoriser(db, null, clock)).once()
    assertEquals(0, forecast.days.sumOf { d -> d.rows.count { it.kind == RowKind.OVERDUE } })
  }

  @Test
  fun aTransactionRemovedFromAContractIsNotMatchedBackBySync() = runTest {
    val history = arrayOf(tx("1", LocalDate(2026, 9, 10), -1099, "NETFLIX"), tx("2", LocalDate(2026, 10, 10), -1099, "NETFLIX"))
    connectAndSync(*history)
    contracts.acceptSuggestion(suggestions.all().single().id)
    val second = TransactionId(db.transactionDao().allBooked().first { it.providerId == "2" }.id)
    contracts.removeFromContract(second)
    clock.advance(kotlin.time.Duration.parse("2h"))
    sync.sync(dev.marzahn.money_cat.data.db.SyncTrigger.MANUAL)
    assertEquals(null, db.linkDao().linkFor(second.value))
    assertEquals(1, db.linkDao().exclusions().size)
    contracts.link(second, contracts.all().single().parts.single().id)
    assertEquals(0, db.linkDao().exclusions().size)
  }

  @Test
  fun anAutomaticAmountFollowsThePaymentsAndAManualOneStays() = runTest {
    connectAndSync(tx("1", LocalDate(2026, 9, 10), -1099, "NETFLIX"), tx("2", LocalDate(2026, 10, 10), -1099, "NETFLIX"))
    contracts.acceptSuggestion(suggestions.all().single().id)
    val partId = contracts.all().single().parts.single().id
    clock.now = Instant.parse("2026-11-20T10:00:00Z")
    bank.delegate.transactions = BankResult.Ok(
      RemoteTransactions(
        listOf(tx("1", LocalDate(2026, 9, 10), -1099, "NETFLIX"), tx("2", LocalDate(2026, 10, 10), -1099, "NETFLIX"), tx("3", LocalDate(2026, 11, 10), -1199, "NETFLIX")),
        emptyList(),
      ),
    )
    sync.sync(dev.marzahn.money_cat.data.db.SyncTrigger.MANUAL)
    assertEquals(Pence(1199), contracts.all().single().parts.single().currentAmount)

    contracts.setAmount(partId, Pence(1500))
    assertEquals(Pence(1500), contracts.all().single().parts.single().currentAmount)
    assertEquals(false, contracts.all().single().parts.single().amountAuto)
    contracts.setAmount(partId, null)
    assertEquals(Pence(1199), contracts.all().single().parts.single().currentAmount)
  }

  @Test
  fun categoryChangeSavedAsRuleAndRenameCreatesAMerchantRule() = runTest {
    connectAndSync(tx("1", LocalDate(2026, 11, 3), -450, "PRET A MANGER"), tx("2", LocalDate(2026, 11, 4), -450, "PRET A MANGER"))
    val repo = TransactionRepository(db)
    val id = TransactionId(db.transactionDao().allBooked().first { it.providerId == "1" }.id)
    val eatingOut = db.categoryDao().categories().first { it.name == "Eating out" }.id
    repo.setCategory(id, CategoryId(eatingOut), saveAsRule = true)
    repo.rename(id, "Pret")
    assertEquals(CategorySource.USER, db.transactionDao().byIds(listOf(id.value)).single().categorySource)
    assertEquals("PRET A MANGER", db.categoryDao().categoryRules().single().pattern)
    assertEquals(CategorySource.RULE, db.transactionDao().allBooked().first { it.providerId == "2" }.categorySource)
    assertEquals(setOf("Pret"), repo.observe().first().map { it.displayName }.toSet())
  }

  @Test
  fun aPlannedPaymentIsForecastUntilItIsDeleted() = runTest {
    connectAndSync()
    val planned = PlannedPaymentRepository(db)
    val id = planned.save("Car service", LocalDate(2026, 11, 20), Pence(-25000))
    val forecasts = ForecastRepository(db, clock, HolidayCalendar(), Categoriser(db, null, clock))
    val row = forecasts.once().days.flatMap { it.rows }.single { it.provenance.plannedId == id }
    assertEquals(RowKind.PLANNED, row.kind)
    planned.delete(id)
    assertEquals(0, forecasts.once().days.sumOf { d -> d.rows.count { it.provenance.plannedId != null } })
  }

  @Test
  fun theLowBalanceThresholdFlagsDays() = runTest {
    connectAndSync()
    val forecasts = ForecastRepository(db, clock, HolidayCalendar(), Categoriser(db, null, clock), flowOf(Pence(5_000_000)))
    assertEquals(true, forecasts.once().lowBalance != null)
  }

  @Test
  fun aCancelledContractDropsItsOverdueOccurrences() = runTest {
    connectAndSync(tx("1", LocalDate(2026, 9, 1), -80000, "LANDLORD"), tx("2", LocalDate(2026, 10, 1), -80000, "LANDLORD"))
    val id: ContractId = contracts.acceptSuggestion(suggestions.all().single().id)!!
    contracts.setCancelled(id, true)
    val forecast = ForecastRepository(db, clock, HolidayCalendar(), Categoriser(db, null, clock)).once()
    assertEquals(0, forecast.days.sumOf { d -> d.rows.count { it.provenance.contractId == id } })
  }
}

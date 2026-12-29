package dev.marzahn.money_cat.data

import dev.marzahn.money_cat.data.bank.BankResult
import dev.marzahn.money_cat.data.bank.GoCardlessBankDataSource
import dev.marzahn.money_cat.data.bank.GoCardlessClient
import dev.marzahn.money_cat.logic.model.parsePence
import dev.marzahn.money_cat.logic.model.Pence
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.logging.Logger
import io.ktor.client.plugins.logging.EMPTY
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.days
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate

class GoCardlessBankDataSourceTest {
  private val clock = FakeClock()
  private val json = headersOf(HttpHeaders.ContentType, "application/json")

  private fun source(responses: Map<String, String>) = GoCardlessBankDataSource(
    GoCardlessClient(
      MockEngine { request ->
        val body = responses.entries.firstOrNull { request.url.encodedPath.endsWith(it.key) }?.value
          ?: """{"access":"A","access_expires":86400,"refresh":"R","refresh_expires":2592000}"""
        respond(body, HttpStatusCode.OK, json)
      },
      FakeSecretStore(SECRETS),
      clock,
      logger = Logger.EMPTY,
    ),
    clock,
  )

  @Test
  fun decimalStringsBecomePenceWithoutFloatingPoint() {
    assertEquals(Pence(-1230), parsePence("-12.30"))
    assertEquals(Pence(1200), parsePence("12"))
    assertEquals(Pence(-1230), parsePence("-12.3"))
    assertNull(parsePence("1.234"))
    assertNull(parsePence("12,00"))
  }

  @Test
  fun transactionsMapWithTheFieldTable() = runTest {
    val result = source(mapOf("/transactions/" to fixture("transactions.json"))).transactions("acc", null, null)
    val value = assertIs<BankResult.Ok<dev.marzahn.money_cat.data.bank.RemoteTransactions>>(result).value
    val (out, income) = value.booked
    assertEquals("c9d5d9d52f7bd8b2f8b3cbd4d4bd8e1e", out.providerId)
    assertEquals(Pence(-1500), out.amount)
    assertEquals("Freshto Ideal", out.counterparty)
    assertEquals(LocalDate(2026, 10, 30), out.bookingDate)
    assertEquals("MON MOTHMA", income.counterparty)
    assertEquals("For the support of Restoration", income.reference)
    val pending = value.pending.single()
    assertNull(pending.providerId)
    assertEquals("Reserved PAYMENT Emperor's Burgers", pending.counterparty)
    assertEquals(LocalDate(2026, 11, 5), pending.bookingDate)
  }

  @Test
  fun otherCurrenciesAreAParseError() = runTest {
    val eur = fixture("transactions.json").replace("\"GBP\"", "\"EUR\"")
    assertIs<BankResult.Parse>(source(mapOf("/transactions/" to eur)).transactions("acc", null, null))
  }

  @Test
  fun anAccountInEurosAcceptsEuros() = runTest {
    val eur = fixture("transactions.json").replace("\"GBP\"", "\"EUR\"")
    assertIs<BankResult.Ok<*>>(source(mapOf("/transactions/" to eur)).transactions("acc", null, null, "EUR"))
  }

  @Test
  fun tooManyFractionDigitsAreAParseError() = runTest {
    val bad = fixture("balances.json").replace("1913.12", "1913.123")
    assertIs<BankResult.Parse>(source(mapOf("/balances/" to bad)).balances("acc"))
  }

  @Test
  fun completingAConnectionReadsSortCodeAndAccountNumberFromTheScan() = runTest {
    val bank = source(mapOf("/requisitions/req/" to fixture("requisition.json"), "/details/" to fixture("details.json")))
    val result = assertIs<BankResult.Ok<dev.marzahn.money_cat.data.bank.ConnectionResult>>(
      bank.completeConnection("req", "agreement", 90),
    ).value
    val account = result.accounts.single()
    assertEquals("309457", account.sortCode)
    assertEquals("12345678", account.accountNumber)
    assertEquals("Main Account", account.displayName)
    assertEquals(1, result.detailsCalls)
    assertEquals(clock.now() + 90.days, result.accessExpiresAt)
  }
}

class SandboxRecordingTest {
  private val clock = FakeClock()

  private fun source(path: String, body: String) = GoCardlessBankDataSource(
    GoCardlessClient(
      MockEngine { request ->
        val text = if (request.url.encodedPath.endsWith(path)) body else """{"access":"A","access_expires":86400,"refresh":"R","refresh_expires":2592000}"""
        respond(text, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
      },
      FakeSecretStore(SECRETS),
      clock,
      logger = Logger.EMPTY,
    ),
    clock,
  )

  @Test
  fun recordedSandboxTransactionsParse() = runTest {
    val result = source("/transactions/", fixture("sandbox-transactions.json")).transactions("acc", null, null, "EUR")
    val value = assertIs<BankResult.Ok<dev.marzahn.money_cat.data.bank.RemoteTransactions>>(result).value
    assertEquals(51, value.booked.size)
    assertEquals(3, value.pending.size)
    assertEquals(51, value.booked.mapNotNull { it.providerId }.toSet().size)
  }

  @Test
  fun recordedSandboxBalancesParse() = runTest {
    val result = source("/balances/", fixture("sandbox-balances.json")).balances("acc", "EUR")
    val balances = assertIs<BankResult.Ok<List<dev.marzahn.money_cat.data.bank.RemoteBalance>>>(result).value
    assertEquals(setOf("expected", "interimAvailable"), balances.map { it.type }.toSet())
  }
}

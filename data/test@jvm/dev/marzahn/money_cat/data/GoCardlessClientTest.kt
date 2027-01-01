package dev.marzahn.money_cat.data

import dev.marzahn.money_cat.data.bank.BankResult
import dev.marzahn.money_cat.data.bank.GoCardlessBankDataSource
import dev.marzahn.money_cat.data.bank.GoCardlessClient
import dev.marzahn.money_cat.data.secrets.SecretName
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.logging.EMPTY
import io.ktor.client.plugins.logging.Logger
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class GoCardlessClientTest {
  private val clock = FakeClock()
  private val json = headersOf(HttpHeaders.ContentType, "application/json")

  private fun MockRequestHandleScope.ok(body: String) = respond(body, HttpStatusCode.OK, json)

  private fun tokenPair(access: String) =
    """{"access":"$access","access_expires":86400,"refresh":"refresh-$access","refresh_expires":2592000}"""

  private fun source(
    secrets: FakeSecretStore = FakeSecretStore(SECRETS),
    logger: Logger = Logger.EMPTY,
    handler: suspend MockRequestHandleScope.(HttpRequestData) -> io.ktor.client.request.HttpResponseData,
  ) = GoCardlessBankDataSource(GoCardlessClient(MockEngine(handler), secrets, clock, logger = logger), clock)

  private fun bearer(request: HttpRequestData) = request.headers[HttpHeaders.Authorization]?.removePrefix("Bearer ")

  @Test
  fun twoConcurrent401sRefreshTheTokenOnce() = runTest {
    val refreshes = AtomicInteger()
    var rejectA = false
    val bank = source { request ->
      when (request.url.encodedPath) {
        "/api/v2/token/new/" -> ok(tokenPair("A"))
        "/api/v2/token/refresh/" -> {
          refreshes.incrementAndGet()
          ok("""{"access":"B","access_expires":86400}""")
        }
        else -> if (rejectA && bearer(request) == "A") {
          respond("""{"summary":"Invalid token","detail":"Token is invalid or expired","status_code":401}""", HttpStatusCode.Unauthorized, json)
        } else {
          ok(fixture("balances.json"))
        }
      }
    }
    bank.balances("acc")
    rejectA = true
    val results = listOf(async { bank.balances("acc") }, async { bank.balances("acc") }).awaitAll()
    results.forEach { assertIs<BankResult.Ok<*>>(it) }
    assertEquals(1, refreshes.get())
  }

  @Test
  fun rejectedRefreshCreatesANewTokenPair() = runTest {
    val newPairs = AtomicInteger()
    val bank = source { request ->
      when (request.url.encodedPath) {
        "/api/v2/token/new/" -> ok(tokenPair(if (newPairs.incrementAndGet() == 1) "A" else "C"))
        "/api/v2/token/refresh/" -> respond("""{"summary":"Invalid token","status_code":401}""", HttpStatusCode.Unauthorized, json)
        else -> if (bearer(request) == "C") ok(fixture("balances.json")) else respond("{}", HttpStatusCode.Unauthorized, json)
      }
    }
    assertIs<BankResult.Ok<*>>(bank.balances("acc"))
    assertEquals(2, newPairs.get())
  }

  @Test
  fun wrongSecretsAreUnauthorized() = runTest {
    val bank = source { respond("""{"summary":"Authentication failed","status_code":401}""", HttpStatusCode.Unauthorized, json) }
    assertEquals(BankResult.Unauthorized, bank.balances("acc"))
  }

  @Test
  fun rateLimitedCallReturnsTheResetTime() = runTest {
    val bank = source { request ->
      if (request.url.encodedPath == "/api/v2/token/new/") {
        ok(tokenPair("A"))
      } else {
        respond(
          """{"summary":"Rate limit exceeded","detail":"Daily request limit set by the Institution has been exceeded.","status_code":429}""",
          HttpStatusCode.TooManyRequests,
          headersOf(
            HttpHeaders.ContentType to listOf("application/json"),
            "HTTP_X_RATELIMIT_ACCOUNT_SUCCESS_REMAINING" to listOf("0"),
            "HTTP_X_RATELIMIT_ACCOUNT_SUCCESS_RESET" to listOf("3600"),
          ),
        )
      }
    }
    val result = assertIs<BankResult.RateLimited>(bank.transactions("acc", null, null))
    assertEquals(clock.now().plus(kotlin.time.Duration.parse("1h")), result.resetAt)
  }

  @Test
  fun endedAgreementIsAccessExpired() = runTest {
    val bank = source { request ->
      if (request.url.encodedPath == "/api/v2/token/new/") {
        ok(tokenPair("A"))
      } else {
        respond(
          """{"summary":"EUA expired","detail":"End User Agreement has expired","type":"AccessExpiredError","status_code":401}""",
          HttpStatusCode.Unauthorized,
          json,
        )
      }
    }
    assertEquals(BankResult.AccessExpired, bank.transactions("acc", null, null))
  }

  @Test
  fun logsContainNoHeadersOrBodies() = runTest {
    val lines = mutableListOf<String>()
    val bank = source(logger = object : Logger {
      override fun log(message: String) {
        lines += message
      }
    }) { request ->
      if (request.url.encodedPath == "/api/v2/token/new/") ok(tokenPair("SECRET-TOKEN")) else ok(fixture("transactions.json"))
    }
    bank.transactions("acc", null, null)
    val all = lines.joinToString("\n")
    assertTrue(all.isNotEmpty())
    assertFalse("SECRET-TOKEN" in all)
    assertFalse("secret_key" in all)
    assertFalse("Freshto" in all)
  }

  @Test
  fun tokensAreStoredWithExpiryTimes() = runTest {
    val secrets = FakeSecretStore(SECRETS)
    val bank = source(secrets) { request ->
      if (request.url.encodedPath == "/api/v2/token/new/") ok(tokenPair("A")) else ok(fixture("balances.json"))
    }
    bank.balances("acc")
    val stored = Json.parseToJsonElement(checkNotNull(secrets.get(SecretName.GOCARDLESS_TOKENS))).jsonObject
    assertEquals("A", stored["access"]?.jsonPrimitive?.content)
    assertEquals((clock.now().toEpochMilliseconds() + 86_400_000).toString(), stored["accessExpiresAt"]?.jsonPrimitive?.content)
  }
}

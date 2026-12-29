package dev.marzahn.money_cat.data.bank

import dev.marzahn.money_cat.data.secrets.SecretStore
import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logger
import io.ktor.client.plugins.logging.Logging
import io.ktor.client.plugins.logging.SIMPLE
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.parameter
import io.ktor.client.request.request
import io.ktor.http.takeFrom
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlinx.datetime.LocalDate
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

internal const val GOCARDLESS_HOST = "bankaccountdata.gocardless.com"

class GoCardlessClient(
  engine: HttpClientEngine,
  secrets: SecretStore,
  private val clock: Clock,
  extraConfig: HttpClientConfig<*>.() -> Unit = {},
  logger: Logger = Logger.SIMPLE,
) {
  private val http = HttpClient(engine) {
    expectSuccess = false
    install(Logging) {
      level = LogLevel.INFO
      this.logger = logger
      sanitizeHeader { true }
    }
    extraConfig()
  }

  private val auth = GoCardlessAuth(
    secrets,
    clock,
    newPair = { id, key ->
      call(TokenPairDto.serializer(), authorized = false) {
        method = HttpMethod.Post
        endpoint("token/new/")
        jsonBody(Json.encodeToString(SecretPairRequest.serializer(), SecretPairRequest(id, key)))
      }
    },
    refresh = { token ->
      call(AccessTokenDto.serializer(), authorized = false) {
        method = HttpMethod.Post
        endpoint("token/refresh/")
        jsonBody(Json.encodeToString(RefreshRequest.serializer(), RefreshRequest(token)))
      }
    },
  )

  suspend fun testCredentials(): BankResult<Unit> = auth.accessToken().map { }

  internal suspend fun institution(id: String) = call(InstitutionDto.serializer()) { endpoint("institutions/$id/") }

  internal suspend fun createAgreement(request: AgreementRequest) = call(AgreementDto.serializer()) {
    method = HttpMethod.Post
    endpoint("agreements/enduser/")
    jsonBody(json.encodeToString(AgreementRequest.serializer(), request))
  }

  internal suspend fun createRequisition(request: RequisitionRequest) = call(RequisitionDto.serializer()) {
    method = HttpMethod.Post
    endpoint("requisitions/")
    jsonBody(json.encodeToString(RequisitionRequest.serializer(), request))
  }

  internal suspend fun requisition(id: String) = call(RequisitionDto.serializer()) { endpoint("requisitions/$id/") }

  internal suspend fun accountDetails(id: String) = call(AccountDetailsResponse.serializer()) { endpoint("accounts/$id/details/") }

  internal suspend fun balances(id: String) = call(BalancesResponse.serializer()) { endpoint("accounts/$id/balances/") }

  internal suspend fun transactions(id: String, from: LocalDate?, to: LocalDate?) =
    call(TransactionsResponse.serializer()) {
      endpoint("accounts/$id/transactions/")
      from?.let { parameter("date_from", it.toString()) }
      to?.let { parameter("date_to", it.toString()) }
    }

  private suspend fun <T> call(
    deserializer: DeserializationStrategy<T>,
    authorized: Boolean = true,
    configure: HttpRequestBuilder.() -> Unit,
  ): BankResult<T> {
    var token: String? = null
    if (authorized) {
      when (val result = auth.accessToken()) {
        is BankResult.Ok -> token = result.value
        else -> return result.map { error("unreachable") }
      }
    }
    var retried = false
    while (true) {
      val response = try {
        http.request {
          configure()
          token?.let { bearerAuth(it) }
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        return BankResult.Network(e)
      }
      val rateLimit = rateLimit(response)
      val text = try {
        response.bodyAsText()
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        return BankResult.Network(e)
      }
      if (response.status.isSuccess()) {
        return try {
          BankResult.Ok(json.decodeFromString(deserializer, text), rateLimit)
        } catch (e: SerializationException) {
          BankResult.Parse("Unexpected response: ${e.message?.take(200)}")
        } catch (e: IllegalArgumentException) {
          BankResult.Parse("Unexpected response: ${e.message?.take(200)}")
        }
      }
      val error = runCatching { json.decodeFromString(ErrorDto.serializer(), text) }.getOrNull()
      val status = response.status.value
      when {
        isAccessExpired(error) -> return BankResult.AccessExpired
        status == 429 -> return BankResult.RateLimited(rateLimit?.resetAt, rateLimit)
        status == 401 && token != null && !retried -> {
          retried = true
          when (val renewed = auth.afterRejection(token)) {
            is BankResult.Ok -> token = renewed.value
            else -> return renewed.map { error("unreachable") }
          }
        }
        status == 401 -> return BankResult.Unauthorized
        else -> return BankResult.Http(status, error?.type)
      }
    }
  }

  private fun rateLimit(response: HttpResponse): RateLimit? {
    fun header(vararg names: String) = names.firstNotNullOfOrNull { response.headers[it] }
    val remaining = header(
      "HTTP_X_RATELIMIT_ACCOUNT_SUCCESS_REMAINING",
      "X-RateLimit-Account-Success-Remaining",
      "HTTP_X_RATELIMIT_REMAINING",
      "X-RateLimit-Remaining",
    )?.trim()?.toIntOrNull()
    val reset = header(
      "HTTP_X_RATELIMIT_ACCOUNT_SUCCESS_RESET",
      "X-RateLimit-Account-Success-Reset",
      "HTTP_X_RATELIMIT_RESET",
      "X-RateLimit-Reset",
    )?.trim()?.toLongOrNull()
    if (remaining == null && reset == null) return null
    return RateLimit(remaining, reset?.let { clock.now() + it.seconds })
  }

  private fun isAccessExpired(error: ErrorDto?): Boolean {
    if (error == null) return false
    val type = error.type.orEmpty()
    if (type.contains("AccessExpired", ignoreCase = true) || type.contains("AccountInactive", ignoreCase = true)) return true
    val text = "${error.summary} ${error.detail}".lowercase()
    return "expired" in text && ("end user agreement" in text || "eua" in text || "access" in text) && "token" !in text
  }

  private fun HttpRequestBuilder.jsonBody(body: String) {
    contentType(ContentType.Application.Json)
    setBody(body)
  }

  private fun HttpRequestBuilder.endpoint(path: String) {
    url.takeFrom("https://$GOCARDLESS_HOST/api/v2/$path")
  }

  internal companion object {
    val json = Json {
      ignoreUnknownKeys = true
      explicitNulls = false
    }
  }
}

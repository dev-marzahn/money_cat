package dev.marzahn.money_cat.data.bank

import dev.marzahn.money_cat.logic.model.Pence
import kotlin.time.Instant
import kotlinx.datetime.LocalDate

data class RateLimit(val remaining: Int?, val resetAt: Instant?)

sealed interface BankResult<out T> {
  data class Ok<T>(val value: T, val rateLimit: RateLimit? = null) : BankResult<T>

  data class RateLimited(val resetAt: Instant?, val rateLimit: RateLimit? = null) : BankResult<Nothing>

  data object Unauthorized : BankResult<Nothing>

  data object AccessExpired : BankResult<Nothing>

  data class Network(val cause: Throwable) : BankResult<Nothing>

  data class Http(val status: Int, val type: String? = null) : BankResult<Nothing>

  data class Parse(val message: String) : BankResult<Nothing>
}

inline fun <T, R> BankResult<T>.map(transform: (T) -> R): BankResult<R> = when (this) {
  is BankResult.Ok -> BankResult.Ok(transform(value), rateLimit)
  is BankResult.RateLimited -> this
  BankResult.Unauthorized -> BankResult.Unauthorized
  BankResult.AccessExpired -> BankResult.AccessExpired
  is BankResult.Network -> this
  is BankResult.Http -> this
  is BankResult.Parse -> this
}

data class Institution(val id: String, val name: String, val transactionTotalDays: Int, val maxAccessValidForDays: Int)

data class ConnectionStart(val link: String, val requisitionId: String, val agreementId: String, val accessValidForDays: Int)

data class RemoteAccount(
  val providerAccountId: String,
  val displayName: String,
  val sortCode: String?,
  val accountNumber: String?,
  val cashAccountType: String?,
  val currency: String = "GBP",
)

data class ConnectionResult(
  val accounts: List<RemoteAccount>,
  val accessExpiresAt: Instant,
  val agreementId: String,
  val detailsCalls: Int,
)

data class RemoteBalance(val type: String, val amount: Pence, val referenceDate: LocalDate?)

data class RemoteTransaction(
  val providerId: String?,
  val bookingDate: LocalDate,
  val valueDate: LocalDate?,
  val amount: Pence,
  val counterparty: String,
  val reference: String?,
  val merchantCategoryCode: String?,
)

data class RemoteTransactions(val booked: List<RemoteTransaction>, val pending: List<RemoteTransaction>)

interface BankDataSource {
  suspend fun institution(id: String): BankResult<Institution>

  suspend fun startConnection(institution: Institution, redirect: String, reference: String): BankResult<ConnectionStart>

  suspend fun completeConnection(
    requisitionId: String,
    agreementId: String,
    accessValidForDays: Int,
    onDetailsCall: () -> Unit = {},
  ): BankResult<ConnectionResult>

  suspend fun balances(accountId: String, currency: String = "GBP"): BankResult<List<RemoteBalance>>

  suspend fun transactions(
    accountId: String,
    from: LocalDate?,
    to: LocalDate?,
    currency: String = "GBP",
  ): BankResult<RemoteTransactions>
}

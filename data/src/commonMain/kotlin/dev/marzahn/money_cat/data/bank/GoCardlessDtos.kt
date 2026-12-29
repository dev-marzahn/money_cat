package dev.marzahn.money_cat.data.bank

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class SecretPairRequest(@SerialName("secret_id") val secretId: String, @SerialName("secret_key") val secretKey: String)

@Serializable
internal data class RefreshRequest(val refresh: String)

@Serializable
internal data class TokenPairDto(
  val access: String,
  @SerialName("access_expires") val accessExpires: Long,
  val refresh: String,
  @SerialName("refresh_expires") val refreshExpires: Long,
)

@Serializable
internal data class AccessTokenDto(val access: String, @SerialName("access_expires") val accessExpires: Long)

@Serializable
internal data class InstitutionDto(
  val id: String,
  val name: String,
  @SerialName("transaction_total_days") val transactionTotalDays: String? = null,
  @SerialName("max_access_valid_for_days") val maxAccessValidForDays: String? = null,
)

@Serializable
internal data class AgreementRequest(
  @SerialName("institution_id") val institutionId: String,
  @SerialName("max_historical_days") val maxHistoricalDays: Int,
  @SerialName("access_valid_for_days") val accessValidForDays: Int,
  @SerialName("access_scope") val accessScope: List<String>,
)

@Serializable
internal data class AgreementDto(
  val id: String,
  @SerialName("institution_id") val institutionId: String? = null,
  @SerialName("max_historical_days") val maxHistoricalDays: Int? = null,
  @SerialName("access_valid_for_days") val accessValidForDays: Int? = null,
  val accepted: String? = null,
)

@Serializable
internal data class RequisitionRequest(
  val redirect: String,
  @SerialName("institution_id") val institutionId: String,
  val agreement: String,
  val reference: String,
  @SerialName("user_language") val userLanguage: String = "EN",
)

@Serializable
internal data class RequisitionDto(
  val id: String,
  val status: String? = null,
  val link: String? = null,
  val accounts: List<String> = emptyList(),
  val reference: String? = null,
  val agreement: String? = null,
)

@Serializable
internal data class AccountDetailsResponse(val account: AccountDetailsDto)

@Serializable
internal data class AccountDetailsDto(
  val resourceId: String? = null,
  val iban: String? = null,
  val scan: String? = null,
  val name: String? = null,
  val displayName: String? = null,
  val product: String? = null,
  val cashAccountType: String? = null,
  val currency: String? = null,
  val ownerName: String? = null,
)

@Serializable
internal data class AmountDto(val amount: String, val currency: String)

@Serializable
internal data class BalancesResponse(val balances: List<BalanceDto> = emptyList())

@Serializable
internal data class BalanceDto(
  val balanceAmount: AmountDto,
  val balanceType: String,
  val referenceDate: String? = null,
)

@Serializable
internal data class TransactionsResponse(val transactions: TransactionsDto)

@Serializable
internal data class TransactionsDto(
  val booked: List<TransactionDto> = emptyList(),
  val pending: List<TransactionDto> = emptyList(),
)

@Serializable
internal data class TransactionDto(
  val transactionId: String? = null,
  val internalTransactionId: String? = null,
  val bookingDate: String? = null,
  val valueDate: String? = null,
  val transactionAmount: AmountDto,
  val creditorName: String? = null,
  val ultimateCreditor: String? = null,
  val debtorName: String? = null,
  val ultimateDebtor: String? = null,
  val remittanceInformationUnstructured: String? = null,
  val remittanceInformationUnstructuredArray: List<String>? = null,
  val merchantCategoryCode: String? = null,
)

@Serializable
internal data class ErrorDto(
  val summary: String? = null,
  val detail: String? = null,
  val type: String? = null,
  @SerialName("status_code") val statusCode: Int? = null,
)

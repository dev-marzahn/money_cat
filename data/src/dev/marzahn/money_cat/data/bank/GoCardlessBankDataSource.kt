package dev.marzahn.money_cat.data.bank

import dev.marzahn.money_cat.logic.model.Pence
import dev.marzahn.money_cat.logic.model.parsePence
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlinx.datetime.LocalDate

const val SANDBOX_INSTITUTION_ID = "SANDBOXFINANCE_SFIN0000"

const val LLOYDS_INSTITUTION_ID = "LLOYDS_LOYDGB2L"

class GoCardlessBankDataSource(private val client: GoCardlessClient, private val clock: Clock) : BankDataSource {
  override suspend fun institution(id: String): BankResult<Institution> = client.institution(id).map { it.toInstitution() }

  override suspend fun startConnection(
    institution: Institution,
    redirect: String,
    reference: String,
  ): BankResult<ConnectionStart> {
    val agreement = client.createAgreement(
      AgreementRequest(
        institutionId = institution.id,
        maxHistoricalDays = institution.transactionTotalDays,
        accessValidForDays = institution.maxAccessValidForDays,
        accessScope = listOf("balances", "details", "transactions"),
      ),
    )
    val agreementDto = (agreement as? BankResult.Ok)?.value ?: return agreement.map { error("unreachable") }
    val requisition = client.createRequisition(RequisitionRequest(redirect, institution.id, agreementDto.id, reference))
    return requisition.map { dto ->
      ConnectionStart(
        link = dto.link.orEmpty(),
        requisitionId = dto.id,
        agreementId = agreementDto.id,
        accessValidForDays = agreementDto.accessValidForDays ?: institution.maxAccessValidForDays,
      )
    }
  }

  override suspend fun completeConnection(
    requisitionId: String,
    agreementId: String,
    accessValidForDays: Int,
    onDetailsCall: () -> Unit,
  ): BankResult<ConnectionResult> {
    val connectedAt = clock.now()
    val requisition = client.requisition(requisitionId)
    val dto = (requisition as? BankResult.Ok)?.value ?: return requisition.map { error("unreachable") }
    val accounts = mutableListOf<RemoteAccount>()
    var calls = 0
    for (id in dto.accounts) {
      calls++
      onDetailsCall()
      when (val details = client.accountDetails(id)) {
        is BankResult.Ok -> accounts += details.value.account.toRemoteAccount(id)
        else -> return details.map { error("unreachable") }
      }
    }
    return BankResult.Ok(
      ConnectionResult(accounts, connectedAt + accessValidForDays.days, dto.agreement ?: agreementId, calls),
    )
  }

  override suspend fun balances(accountId: String, currency: String): BankResult<List<RemoteBalance>> =
    when (val result = client.balances(accountId)) {
      is BankResult.Ok -> parsing {
        BankResult.Ok(
          result.value.balances.map {
            RemoteBalance(it.balanceType, parseAmount(it.balanceAmount, currency), it.referenceDate?.let(LocalDate::parse))
          },
          result.rateLimit,
        )
      }
      else -> result.map { error("unreachable") }
    }

  override suspend fun transactions(
    accountId: String,
    from: LocalDate?,
    to: LocalDate?,
    currency: String,
  ): BankResult<RemoteTransactions> = when (val result = client.transactions(accountId, from, to)) {
    is BankResult.Ok -> parsing {
      val dto = result.value.transactions
      BankResult.Ok(RemoteTransactions(dto.booked.map { it.toRemote(currency) }, dto.pending.map { it.toRemote(currency) }), result.rateLimit)
    }
    else -> result.map { error("unreachable") }
  }

  private inline fun <T> parsing(block: () -> BankResult<T>): BankResult<T> = try {
    block()
  } catch (e: ParseException) {
    BankResult.Parse(e.message.orEmpty())
  } catch (e: IllegalArgumentException) {
    BankResult.Parse("Malformed date: ${e.message?.take(100)}")
  }
}

internal class ParseException(message: String) : Exception(message)

private fun InstitutionDto.toInstitution() = Institution(
  id = id,
  name = name,
  transactionTotalDays = transactionTotalDays?.toIntOrNull() ?: 90,
  maxAccessValidForDays = maxAccessValidForDays?.toIntOrNull() ?: 90,
)

private fun AccountDetailsDto.toRemoteAccount(id: String): RemoteAccount {
  val digits = scan?.filter { it.isDigit() }
  val valid = digits != null && digits.length == 14
  return RemoteAccount(
    providerAccountId = id,
    displayName = displayName ?: name ?: product ?: "Account",
    sortCode = if (valid) digits.substring(0, 6) else null,
    accountNumber = if (valid) digits.substring(6) else null,
    cashAccountType = cashAccountType,
    currency = currency ?: "GBP",
  )
}

private fun TransactionDto.toRemote(currency: String): RemoteTransaction {
  val amount = parseAmount(transactionAmount, currency)
  val unstructured = remittanceInformationUnstructured
    ?: remittanceInformationUnstructuredArray?.joinToString(" ")?.takeIf { it.isNotBlank() }
  val counterparty = if (amount.value < 0) {
    creditorName ?: ultimateCreditor ?: unstructured
  } else {
    debtorName ?: ultimateDebtor ?: unstructured
  }
  val date = bookingDate ?: valueDate ?: throw ParseException("Transaction without a date")
  return RemoteTransaction(
    providerId = internalTransactionId ?: transactionId,
    bookingDate = LocalDate.parse(date),
    valueDate = valueDate?.let(LocalDate::parse),
    amount = amount,
    counterparty = counterparty.orEmpty(),
    reference = unstructured,
    merchantCategoryCode = merchantCategoryCode,
  )
}

private fun parseAmount(amount: AmountDto, currency: String): Pence {
  if (amount.currency != currency) throw ParseException("Currency ${amount.currency} is not $currency")
  return parsePence(amount.amount) ?: throw ParseException("Malformed amount")
}

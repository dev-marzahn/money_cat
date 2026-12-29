package dev.marzahn.money_cat.data

import dev.marzahn.money_cat.data.bank.BankDataSource
import dev.marzahn.money_cat.data.bank.BankResult
import dev.marzahn.money_cat.data.bank.ConnectionResult
import dev.marzahn.money_cat.data.bank.ConnectionStart
import dev.marzahn.money_cat.data.bank.Institution
import dev.marzahn.money_cat.data.bank.RemoteBalance
import dev.marzahn.money_cat.data.bank.RemoteTransaction
import dev.marzahn.money_cat.data.bank.RemoteTransactions
import dev.marzahn.money_cat.logic.model.Pence
import kotlinx.datetime.LocalDate

class FakeBank : BankDataSource {
  var balances: BankResult<List<RemoteBalance>> =
    BankResult.Ok(listOf(RemoteBalance("interimAvailable", Pence(100000), null)))
  var transactions: BankResult<RemoteTransactions> = BankResult.Ok(RemoteTransactions(emptyList(), emptyList()))
  val transactionCalls = mutableListOf<LocalDate?>()

  override suspend fun institution(id: String): BankResult<Institution> =
    BankResult.Ok(Institution("SANDBOX", "Sandbox", 730, 90))

  override suspend fun startConnection(institution: Institution, redirect: String, reference: String) =
    BankResult.Ok(ConnectionStart("https://link", "req", "agr", 90))

  override suspend fun completeConnection(requisitionId: String, agreementId: String, accessValidForDays: Int, onDetailsCall: () -> Unit): BankResult<ConnectionResult> =
    error("not used")

  override suspend fun balances(accountId: String, currency: String) = balances

  override suspend fun transactions(accountId: String, from: LocalDate?, to: LocalDate?, currency: String): BankResult<RemoteTransactions> {
    transactionCalls += from
    return transactions
  }

  companion object {
    fun tx(id: String?, date: LocalDate, pence: Long, counterparty: String) =
      RemoteTransaction(id, date, null, Pence(pence), counterparty, null, null)
  }
}

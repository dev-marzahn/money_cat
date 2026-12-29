package dev.marzahn.money_cat.data.db

import dev.marzahn.money_cat.logic.model.AmountChange
import dev.marzahn.money_cat.logic.model.CategoryId
import dev.marzahn.money_cat.logic.model.Contract
import dev.marzahn.money_cat.logic.model.ContractId
import dev.marzahn.money_cat.logic.model.ContractPart
import dev.marzahn.money_cat.logic.model.OccurrenceOverride
import dev.marzahn.money_cat.logic.model.PartId
import dev.marzahn.money_cat.logic.model.Pence
import dev.marzahn.money_cat.logic.model.Schedule
import dev.marzahn.money_cat.logic.model.TransactionId
import dev.marzahn.money_cat.logic.model.Txn

fun toContracts(
  contracts: List<ContractEntity>,
  parts: List<ContractPartEntity>,
  amounts: List<AmountChangeEntity>,
): List<Contract> {
  val amountsByPart = amounts.groupBy { it.partId }
  val partsByContract = parts.groupBy { it.contractId }
  return contracts.map { contract ->
    Contract(
      id = ContractId(contract.id),
      name = contract.name,
      categoryId = contract.categoryId?.let(::CategoryId),
      direction = contract.direction,
      isSalary = contract.isSalary,
      parts = partsByContract[contract.id].orEmpty().mapNotNull { part ->
        val changes = amountsByPart[part.id].orEmpty()
        if (changes.isEmpty()) null else part.toPart(changes)
      },
    )
  }
}

fun ContractPartEntity.toSchedule() = Schedule(
  intervalCount = intervalCount,
  intervalUnit = intervalUnit,
  anchor = anchorDate,
  dayOfMonth = dayOfMonth,
  excludedMonths = excludedMonths,
  shift = shift,
  endDate = endDate,
)

fun ContractPartEntity.toPart(amounts: List<AmountChangeEntity>) = ContractPart(
  id = PartId(id),
  label = label,
  schedule = toSchedule(),
  startDate = startDate,
  amounts = amounts.map { AmountChange(it.effectiveFrom, Pence(it.amountPence), it.origin) },
  amountAuto = amountAuto,
)

fun OccurrenceOverrideEntity.toOverride() = OccurrenceOverride(
  partId = PartId(partId),
  nominalDate = nominalDate,
  newDate = newDate,
  newAmount = newAmountPence?.let(::Pence),
  skipped = skipped,
)

fun BankTransactionEntity.toBooked() = Txn.Booked(
  id = TransactionId(id),
  date = bookingDate,
  amount = Pence(amountPence),
  cleanedText = cleanedText,
  categoryId = categoryId?.let(::CategoryId),
)

fun PendingTransactionEntity.toPending() = Txn.Pending(pendingKey, date, Pence(amountPence), cleanedText)

fun LinkedTransactionRow.toBooked() = Txn.Booked(TransactionId(transactionId), bookingDate, Pence(amountPence), cleanedText)

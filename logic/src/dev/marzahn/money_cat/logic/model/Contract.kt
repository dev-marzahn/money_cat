package dev.marzahn.money_cat.logic.model

import kotlinx.datetime.LocalDate

data class Contract(
  val id: ContractId,
  val name: String,
  val categoryId: CategoryId?,
  val direction: Direction,
  val isSalary: Boolean,
  val parts: List<ContractPart>,
)

data class ContractPart(
  val id: PartId,
  val label: String,
  val schedule: Schedule,
  val startDate: LocalDate,
  val amounts: List<AmountChange>,
  val amountAuto: Boolean = true,
) {
  fun amountChangeOn(nominalDate: LocalDate): AmountChange {
    val sorted = amounts.sortedBy { it.effectiveFrom }
    return sorted.lastOrNull { it.effectiveFrom <= nominalDate } ?: sorted.first()
  }

  val currentAmount: Pence get() = amounts.maxBy { it.effectiveFrom }.amount

  val isEnded: Boolean get() = schedule.endDate != null
}

enum class AmountOrigin { DETECTED, MANUAL, EDITED }

data class AmountChange(val effectiveFrom: LocalDate, val amount: Pence, val origin: AmountOrigin)

data class OccurrenceOverride(
  val partId: PartId,
  val nominalDate: LocalDate,
  val newDate: LocalDate? = null,
  val newAmount: Pence? = null,
  val skipped: Boolean = false,
)

enum class LinkSource { AUTO, JEV, USER }

data class TransactionLink(val transactionId: TransactionId, val partId: PartId, val source: LinkSource)

data class PendingMatch(val pendingKey: String, val partId: PartId)

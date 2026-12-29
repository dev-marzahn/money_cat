package dev.marzahn.money_cat.logic.model

import kotlinx.datetime.LocalDate

enum class Direction { IN, OUT }

sealed interface Txn {
  val date: LocalDate
  val amount: Pence
  val cleanedText: String
  val direction: Direction get() = if (amount.value < 0) Direction.OUT else Direction.IN

  data class Booked(
    val id: TransactionId,
    override val date: LocalDate,
    override val amount: Pence,
    override val cleanedText: String,
    val categoryId: CategoryId? = null,
  ) : Txn

  data class Pending(
    val pendingKey: String,
    override val date: LocalDate,
    override val amount: Pence,
    override val cleanedText: String,
  ) : Txn
}

data class PlannedPayment(val id: PlannedId, val name: String, val date: LocalDate, val amount: Pence)

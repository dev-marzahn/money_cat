package dev.marzahn.money_cat.logic.model

import kotlin.jvm.JvmInline

@JvmInline value class AccountId(val value: Long)

@JvmInline value class TransactionId(val value: Long)

@JvmInline value class ContractId(val value: Long)

@JvmInline value class PartId(val value: Long)

@JvmInline value class CategoryId(val value: Long)

@JvmInline value class BudgetId(val value: Long)

@JvmInline value class SuggestionId(val value: Long)

@JvmInline value class PlannedId(val value: Long)

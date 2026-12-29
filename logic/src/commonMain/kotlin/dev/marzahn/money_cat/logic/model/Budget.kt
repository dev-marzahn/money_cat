package dev.marzahn.money_cat.logic.model

data class Budget(val id: BudgetId, val categoryId: CategoryId, val monthlyAmount: Pence)

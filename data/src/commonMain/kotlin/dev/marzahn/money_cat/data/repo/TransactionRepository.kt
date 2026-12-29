package dev.marzahn.money_cat.data.repo

import dev.marzahn.money_cat.data.db.BankTransactionEntity
import dev.marzahn.money_cat.data.db.CategoryRuleEntity
import dev.marzahn.money_cat.data.db.CategorySource
import dev.marzahn.money_cat.data.db.MerchantRuleEntity
import dev.marzahn.money_cat.data.db.MoneyCatDatabase
import dev.marzahn.money_cat.data.db.PendingTransactionEntity
import dev.marzahn.money_cat.logic.model.CategoryId
import dev.marzahn.money_cat.logic.model.Direction
import dev.marzahn.money_cat.logic.model.LinkSource
import dev.marzahn.money_cat.logic.model.PartId
import dev.marzahn.money_cat.logic.model.TransactionId
import dev.marzahn.money_cat.logic.text.DescriptionCleaner
import dev.marzahn.money_cat.logic.text.PatternRule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus

data class TransactionView(val row: BankTransactionEntity, val displayName: String)

class TransactionRepository(private val db: MoneyCatDatabase) {
  private class MerchantRule(val row: MerchantRuleEntity) : PatternRule {
    override val pattern: String get() = row.pattern
  }

  fun observe(): Flow<List<TransactionView>> =
    combine(db.transactionDao().observeBooked(), db.categoryDao().observeMerchantRules()) { rows, rules ->
      val merchants = rules.map(::MerchantRule)
      rows.map { TransactionView(it, DescriptionCleaner.bestRule(merchants, it.cleanedText)?.row?.displayName ?: it.cleanedText) }
    }.flowOn(Dispatchers.Default)

  fun observePending(): Flow<List<PendingTransactionEntity>> = db.transactionDao().observePending()

  suspend fun setCategory(id: TransactionId, categoryId: CategoryId, saveAsRule: Boolean) = db.write {
    db.transactionDao().setCategory(id.value, categoryId.value, CategorySource.USER, needsReview = false)
    if (saveAsRule) {
      val row = db.transactionDao().byIds(listOf(id.value)).single()
      db.categoryDao().insertCategoryRule(CategoryRuleEntity(pattern = row.cleanedText, categoryId = categoryId.value))
      db.transactionDao().uncategorised()
        .filter { DescriptionCleaner.matches(row.cleanedText, it.cleanedText) }
        .forEach { db.transactionDao().setCategory(it.id, categoryId.value, CategorySource.RULE, needsReview = false) }
    }
  }

  suspend fun rename(id: TransactionId, displayName: String) = db.write {
    val row = db.transactionDao().byIds(listOf(id.value)).single()
    db.categoryDao().insertMerchantRule(MerchantRuleEntity(pattern = row.cleanedText, displayName = displayName))
  }

  suspend fun linkCandidates(partId: PartId, today: LocalDate): List<BankTransactionEntity> {
    val part = db.contractDao().part(partId.value) ?: return emptyList()
    val contract = db.contractDao().contract(part.contractId) ?: return emptyList()
    val userLinked = db.linkDao().linked().filter { it.source == LinkSource.USER }.map { it.transactionId }.toSet()
    val since = today.minus(60, DateTimeUnit.DAY)
    return db.transactionDao().allBooked().filter {
      it.bookingDate >= since && it.id !in userLinked &&
        (if (contract.direction == Direction.OUT) it.amountPence < 0 else it.amountPence > 0)
    }
  }
}

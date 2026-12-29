package dev.marzahn.money_cat.data.repo

import dev.marzahn.money_cat.data.db.CategoryEntity
import dev.marzahn.money_cat.data.db.CategoryRuleEntity
import dev.marzahn.money_cat.data.db.MerchantRuleEntity
import dev.marzahn.money_cat.data.db.MoneyCatDatabase
import kotlinx.coroutines.flow.Flow

class CategoryRepository(private val db: MoneyCatDatabase) {
  private val dao get() = db.categoryDao()

  fun categories(): Flow<List<CategoryEntity>> = dao.observeCategories()

  fun categoryRules(): Flow<List<CategoryRuleEntity>> = dao.observeCategoryRules()

  fun merchantRules(): Flow<List<MerchantRuleEntity>> = dao.observeMerchantRules()

  suspend fun add(name: String) = db.write { dao.insertCategory(CategoryEntity(name = name, icon = "category", isSeed = false)) }

  suspend fun rename(id: Long, name: String) = db.write { dao.rename(id, name) }

  suspend fun delete(id: Long): Boolean = db.write {
    if (dao.usageCount(id) > 0) {
      false
    } else {
      dao.deleteCategory(id)
      true
    }
  }

  suspend fun deleteCategoryRule(id: Long) = db.write { dao.deleteCategoryRule(id) }

  suspend fun deleteMerchantRule(id: Long) = db.write { dao.deleteMerchantRule(id) }
}

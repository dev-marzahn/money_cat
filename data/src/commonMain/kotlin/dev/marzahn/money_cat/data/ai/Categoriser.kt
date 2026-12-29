package dev.marzahn.money_cat.data.ai

import dev.marzahn.money_cat.data.db.BankTransactionEntity
import dev.marzahn.money_cat.data.db.CategoryGuessEntity
import dev.marzahn.money_cat.data.db.CategoryRuleEntity
import dev.marzahn.money_cat.data.db.CategorySource
import dev.marzahn.money_cat.data.db.MoneyCatDatabase
import dev.marzahn.money_cat.logic.model.Direction
import dev.marzahn.money_cat.logic.text.DescriptionCleaner
import dev.marzahn.money_cat.logic.text.PatternRule
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Clock

private class Rule(val row: CategoryRuleEntity) : PatternRule {
  override val pattern: String get() = row.pattern
}

class Categoriser(private val db: MoneyCatDatabase, private val jev: JevClient?, private val clock: Clock) {
  suspend fun applyRules(rows: List<BankTransactionEntity>) {
    if (rows.isEmpty()) return
    val rules = db.categoryDao().categoryRules().map(::Rule)
    if (rules.isEmpty()) return
    for (row in rows) {
      val rule = DescriptionCleaner.bestRule(rules, row.cleanedText) ?: continue
      db.transactionDao().setCategory(row.id, rule.row.categoryId, CategorySource.RULE, needsReview = false)
    }
  }

  suspend fun categoriseAll(): CategoriseResult {
    val dao = db.transactionDao()
    val categoryDao = db.categoryDao()
    val pending = dao.uncategorised()
    if (pending.isEmpty()) return CategoriseResult(0, 0, 0)
    val rules = categoryDao.categoryRules().map(::Rule)
    val guesses = categoryDao.guesses().associateBy { it.cleanedText to it.direction }.toMutableMap()
    val categories = categoryDao.categories()
    var byRule = 0
    var byGuess = 0
    var jevCalls = 0
    val failed = mutableSetOf<Pair<String, Direction>>()
    for (row in pending) {
      val rule = DescriptionCleaner.bestRule(rules, row.cleanedText)
      if (rule != null) {
        dao.setCategory(row.id, rule.row.categoryId, CategorySource.RULE, needsReview = false)
        byRule++
        continue
      }
      val key = row.cleanedText to direction(row)
      if (key in failed || row.cleanedText.isBlank()) continue
      var guess = guesses[key]
      if (guess == null && jev != null) {
        jevCalls++
        val choice = try {
          jev.choose(
            question = "Which spending category does this bank transaction belong to?",
            options = categories.map { JevOption(it.id.toString(), it.name) },
            context = "${if (key.second == Direction.OUT) "Money out" else "Money in"}: ${row.cleanedText}",
          )
        } catch (e: CancellationException) {
          throw e
        } catch (_: Exception) {
          null
        }
        val categoryId = choice?.id?.toLongOrNull()?.takeIf { id -> categories.any { it.id == id } }
        if (choice == null || categoryId == null) {
          failed += key
          continue
        }
        guess = CategoryGuessEntity(key.first, key.second, categoryId, choice.confidence, clock.now())
        categoryDao.upsertGuess(guess)
        guesses[key] = guess
      }
      if (guess == null) continue
      dao.setCategory(row.id, guess.categoryId, CategorySource.JEV, guess.confidence < JevThresholds.REVIEW)
      byGuess++
    }
    return CategoriseResult(byRule, byGuess, jevCalls)
  }

  fun categoryForPending(
    cleanedText: String,
    direction: Direction,
    rules: List<CategoryRuleEntity>,
    guesses: List<CategoryGuessEntity>,
  ): Long? = DescriptionCleaner.bestRule(rules.map(::Rule), cleanedText)?.row?.categoryId
    ?: guesses.firstOrNull { it.cleanedText == cleanedText && it.direction == direction }?.categoryId

  private fun direction(row: BankTransactionEntity) = if (row.amountPence < 0) Direction.OUT else Direction.IN
}

data class CategoriseResult(val byRule: Int, val byGuess: Int, val jevCalls: Int)

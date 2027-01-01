package dev.marzahn.money_cat.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import dev.marzahn.money_cat.logic.model.LinkSource
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.LocalDate

@Dao
interface AccountDao {
  @Insert
  suspend fun insert(account: AccountEntity): Long

  @Upsert
  suspend fun upsert(account: AccountEntity)

  @Query("SELECT * FROM account ORDER BY id LIMIT 1")
  suspend fun current(): AccountEntity?

  @Query("SELECT * FROM account ORDER BY id LIMIT 1")
  fun observeCurrent(): Flow<AccountEntity?>

  @Query("SELECT * FROM account WHERE sortCode = :sortCode AND accountNumber = :accountNumber LIMIT 1")
  suspend fun findBySortCodeAndNumber(sortCode: String, accountNumber: String): AccountEntity?

  @Query("SELECT * FROM balance WHERE accountId = :accountId")
  suspend fun balances(accountId: Long): List<BalanceEntity>

  @Query("SELECT * FROM balance")
  fun observeBalances(): Flow<List<BalanceEntity>>

  @Query("DELETE FROM balance WHERE accountId = :accountId")
  suspend fun deleteBalances(accountId: Long)

  @Insert
  suspend fun insertBalances(rows: List<BalanceEntity>)
}

@Dao
interface TransactionDao {
  @Query("SELECT * FROM bank_transaction WHERE accountId = :accountId AND providerId = :providerId")
  suspend fun findBookedByProviderId(accountId: Long, providerId: String): BankTransactionEntity?

  @Insert
  suspend fun insertBooked(row: BankTransactionEntity): Long

  @Query(
    """UPDATE bank_transaction SET bookingDate = :bookingDate, valueDate = :valueDate, amountPence = :amountPence,
       counterpartyRaw = :counterpartyRaw, reference = :reference, merchantCategoryCode = :merchantCategoryCode,
       cleanedText = :cleanedText WHERE id = :id""",
  )
  suspend fun updateBankColumns(
    id: Long,
    bookingDate: LocalDate,
    valueDate: LocalDate?,
    amountPence: Long,
    counterpartyRaw: String,
    reference: String?,
    merchantCategoryCode: String?,
    cleanedText: String,
  )

  @Query("UPDATE bank_transaction SET cleanedText = :cleanedText WHERE id = :id")
  suspend fun updateCleanedText(id: Long, cleanedText: String)

  @Query("SELECT MAX(bookingDate) FROM bank_transaction WHERE accountId = :accountId")
  suspend fun latestBookingDate(accountId: Long): LocalDate?

  @Query("SELECT * FROM bank_transaction ORDER BY bookingDate DESC, id DESC")
  fun observeBooked(): Flow<List<BankTransactionEntity>>

  @Query("SELECT * FROM bank_transaction ORDER BY bookingDate DESC, id DESC")
  suspend fun allBooked(): List<BankTransactionEntity>

  @Query("SELECT * FROM bank_transaction WHERE id NOT IN (SELECT transactionId FROM transaction_link)")
  suspend fun unlinkedBooked(): List<BankTransactionEntity>

  @Query("SELECT * FROM bank_transaction WHERE categorySource = 'NONE' ORDER BY bookingDate DESC, id DESC")
  suspend fun uncategorised(): List<BankTransactionEntity>

  @Query("SELECT * FROM bank_transaction WHERE id IN (:ids)")
  suspend fun byIds(ids: List<Long>): List<BankTransactionEntity>

  @Query("UPDATE bank_transaction SET categoryId = :categoryId, categorySource = :source, categoryNeedsReview = :needsReview WHERE id = :id")
  suspend fun setCategory(id: Long, categoryId: Long?, source: CategorySource, needsReview: Boolean)

  @Query("SELECT * FROM pending_transaction ORDER BY date DESC, pendingKey")
  fun observePending(): Flow<List<PendingTransactionEntity>>

  @Query("SELECT * FROM pending_transaction WHERE accountId = :accountId ORDER BY date DESC, pendingKey")
  suspend fun pending(accountId: Long): List<PendingTransactionEntity>

  @Query("DELETE FROM pending_transaction WHERE accountId = :accountId")
  suspend fun deletePending(accountId: Long)

  @Insert
  suspend fun insertPending(rows: List<PendingTransactionEntity>)

  @Transaction
  suspend fun replacePending(accountId: Long, rows: List<PendingTransactionEntity>) {
    deletePending(accountId)
    insertPending(rows)
  }
}

data class LinkedTransactionRow(
  val partId: Long,
  val transactionId: Long,
  val bookingDate: LocalDate,
  val amountPence: Long,
  val cleanedText: String,
  val source: LinkSource,
)

@Dao
interface ContractDao {
  @Insert
  suspend fun insertContract(row: ContractEntity): Long

  @Insert
  suspend fun insertPart(row: ContractPartEntity): Long

  @Insert
  suspend fun insertAmountChange(row: AmountChangeEntity): Long

  @Upsert
  suspend fun upsertAmountChange(row: AmountChangeEntity)

  @Query("DELETE FROM amount_change WHERE id = :id")
  suspend fun deleteAmountChange(id: Long)

  @Upsert
  suspend fun updateContract(row: ContractEntity)

  @Upsert
  suspend fun updatePart(row: ContractPartEntity)

  @Query("DELETE FROM contract WHERE id = :id")
  suspend fun deleteContract(id: Long)

  @Query("DELETE FROM contract_part WHERE id = :id")
  suspend fun deletePart(id: Long)

  @Query("UPDATE contract_part SET endDate = :endDate WHERE contractId = :contractId")
  suspend fun endParts(contractId: Long, endDate: LocalDate?)

  @Query("SELECT * FROM contract_part WHERE contractId = :contractId ORDER BY id")
  suspend fun partsOf(contractId: Long): List<ContractPartEntity>

  @Query("SELECT * FROM contract ORDER BY name")
  fun observeContracts(): Flow<List<ContractEntity>>

  @Query("SELECT * FROM contract ORDER BY name")
  suspend fun contracts(): List<ContractEntity>

  @Query("SELECT * FROM contract WHERE id = :id")
  suspend fun contract(id: Long): ContractEntity?

  @Query("SELECT * FROM contract_part ORDER BY contractId, id")
  fun observeParts(): Flow<List<ContractPartEntity>>

  @Query("SELECT * FROM contract_part ORDER BY contractId, id")
  suspend fun parts(): List<ContractPartEntity>

  @Query("SELECT * FROM contract_part WHERE id = :id")
  suspend fun part(id: Long): ContractPartEntity?

  @Query("SELECT * FROM amount_change ORDER BY partId, effectiveFrom")
  fun observeAmountChanges(): Flow<List<AmountChangeEntity>>

  @Query("SELECT * FROM amount_change ORDER BY partId, effectiveFrom")
  suspend fun amountChanges(): List<AmountChangeEntity>

  @Query("SELECT * FROM occurrence_override")
  fun observeOverrides(): Flow<List<OccurrenceOverrideEntity>>

  @Query("SELECT * FROM occurrence_override")
  suspend fun overrides(): List<OccurrenceOverrideEntity>

  @Upsert
  suspend fun upsertOverride(row: OccurrenceOverrideEntity)

  @Query("UPDATE contract SET isSalary = 0 WHERE id != :keepId")
  suspend fun clearOtherSalaryFlags(keepId: Long)
}

@Dao
interface LinkDao {
  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(rows: List<TransactionLinkEntity>)

  @Query("DELETE FROM transaction_link WHERE transactionId = :transactionId")
  suspend fun delete(transactionId: Long)

  @Query(
    """SELECT l.partId, l.transactionId, t.bookingDate, t.amountPence, t.cleanedText, l.source
       FROM transaction_link l JOIN bank_transaction t ON t.id = l.transactionId ORDER BY t.bookingDate""",
  )
  fun observeLinked(): Flow<List<LinkedTransactionRow>>

  @Query(
    """SELECT l.partId, l.transactionId, t.bookingDate, t.amountPence, t.cleanedText, l.source
       FROM transaction_link l JOIN bank_transaction t ON t.id = l.transactionId ORDER BY t.bookingDate""",
  )
  suspend fun linked(): List<LinkedTransactionRow>

  @Query("SELECT * FROM transaction_link WHERE transactionId = :transactionId")
  suspend fun linkFor(transactionId: Long): TransactionLinkEntity?

  @Query("SELECT * FROM jev_match_rejection")
  suspend fun rejections(): List<JevMatchRejectionEntity>

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insertRejection(row: JevMatchRejectionEntity)

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insertExclusion(row: ExcludedTransactionEntity)

  @Query("DELETE FROM excluded_transaction WHERE transactionId = :transactionId")
  suspend fun deleteExclusions(transactionId: Long)

  @Query("SELECT * FROM excluded_transaction")
  suspend fun exclusions(): List<ExcludedTransactionEntity>

  @Query("SELECT * FROM excluded_transaction")
  fun observeExclusions(): Flow<List<ExcludedTransactionEntity>>

  @Query("SELECT transactionId, partId FROM jev_match_rejection UNION SELECT transactionId, partId FROM excluded_transaction")
  suspend fun neverMatch(): List<JevMatchRejectionEntity>
}

@Dao
interface SuggestionDao {
  @Query("SELECT * FROM suggestion ORDER BY id")
  fun observeAll(): Flow<List<SuggestionEntity>>

  @Query("SELECT * FROM suggestion ORDER BY id")
  suspend fun all(): List<SuggestionEntity>

  @Query("SELECT * FROM suggestion WHERE id = :id")
  suspend fun byId(id: Long): SuggestionEntity?

  @Upsert
  suspend fun upsert(row: SuggestionEntity)

  @Query("DELETE FROM suggestion WHERE id = :id")
  suspend fun delete(id: Long)

  @Query("DELETE FROM suggestion WHERE fingerprint NOT IN (:keep)")
  suspend fun deleteAllExcept(keep: List<String>)

  @Query("SELECT fingerprint FROM dismissed_suggestion")
  suspend fun dismissedFingerprints(): List<String>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun dismiss(row: DismissedSuggestionEntity)
}

@Dao
interface CategoryDao {
  @Query("SELECT * FROM category ORDER BY name")
  fun observeCategories(): Flow<List<CategoryEntity>>

  @Query("SELECT * FROM category ORDER BY name")
  suspend fun categories(): List<CategoryEntity>

  @Insert
  suspend fun insertCategory(row: CategoryEntity): Long

  @Query("UPDATE category SET name = :name WHERE id = :id")
  suspend fun rename(id: Long, name: String)

  @Query(
    """SELECT (SELECT COUNT(*) FROM bank_transaction WHERE categoryId = :id) +
       (SELECT COUNT(*) FROM contract WHERE categoryId = :id) +
       (SELECT COUNT(*) FROM category_rule WHERE categoryId = :id) +
       (SELECT COUNT(*) FROM budget WHERE categoryId = :id)""",
  )
  suspend fun usageCount(id: Long): Int

  @Query("DELETE FROM category WHERE id = :id")
  suspend fun deleteCategory(id: Long)

  @Query("SELECT * FROM category_rule")
  fun observeCategoryRules(): Flow<List<CategoryRuleEntity>>

  @Query("SELECT * FROM category_rule")
  suspend fun categoryRules(): List<CategoryRuleEntity>

  @Insert
  suspend fun insertCategoryRule(row: CategoryRuleEntity): Long

  @Query("DELETE FROM category_rule WHERE id = :id")
  suspend fun deleteCategoryRule(id: Long)

  @Query("SELECT * FROM merchant_rule")
  fun observeMerchantRules(): Flow<List<MerchantRuleEntity>>

  @Query("SELECT * FROM merchant_rule")
  suspend fun merchantRules(): List<MerchantRuleEntity>

  @Insert
  suspend fun insertMerchantRule(row: MerchantRuleEntity): Long

  @Query("DELETE FROM merchant_rule WHERE id = :id")
  suspend fun deleteMerchantRule(id: Long)

  @Query("SELECT * FROM category_guess")
  fun observeGuesses(): Flow<List<CategoryGuessEntity>>

  @Query("SELECT * FROM category_guess")
  suspend fun guesses(): List<CategoryGuessEntity>

  @Upsert
  suspend fun upsertGuess(row: CategoryGuessEntity)
}

@Dao
interface BudgetDao {
  @Query("SELECT * FROM budget")
  fun observeBudgets(): Flow<List<BudgetEntity>>

  @Upsert
  suspend fun upsert(row: BudgetEntity)

  @Query("DELETE FROM budget WHERE id = :id")
  suspend fun delete(id: Long)
}

@Dao
interface PlannedPaymentDao {
  @Query("SELECT * FROM planned_payment ORDER BY date, id")
  fun observe(): Flow<List<PlannedPaymentEntity>>

  @Upsert
  suspend fun upsert(row: PlannedPaymentEntity): Long

  @Query("DELETE FROM planned_payment WHERE id = :id")
  suspend fun delete(id: Long)
}

data class CallCounts(val balances: Int, val transactions: Int, val details: Int)

@Dao
interface SyncRunDao {
  @Insert
  suspend fun insert(row: SyncRunEntity): Long

  @Query("DELETE FROM sync_run WHERE id NOT IN (SELECT id FROM sync_run ORDER BY startedAt DESC, id DESC LIMIT :keep)")
  suspend fun pruneSyncRuns(keep: Int = 200)

  @Query("SELECT * FROM sync_run ORDER BY startedAt DESC, id DESC LIMIT :limit")
  suspend fun recent(limit: Int = 200): List<SyncRunEntity>

  @Query("SELECT * FROM sync_run WHERE outcome = 'SUCCESS' AND transactionsCalls > 0 ORDER BY startedAt DESC, id DESC LIMIT 1")
  suspend fun latestSuccess(): SyncRunEntity?

  @Query(
    """SELECT
       COALESCE(SUM(CASE WHEN errorType IN ('UNAUTHORIZED', 'NETWORK') AND transactionsCalls = 0 THEN 0 ELSE balancesCalls END), 0) AS balances,
       COALESCE(SUM(CASE WHEN errorType IN ('UNAUTHORIZED', 'NETWORK') THEN 0 ELSE transactionsCalls END), 0) AS transactions,
       COALESCE(SUM(detailsCalls), 0) AS details FROM sync_run WHERE startedAt > :since""",
  )
  suspend fun callsSince(since: Instant): CallCounts

  @Query("SELECT * FROM sync_run ORDER BY startedAt DESC, id DESC LIMIT :limit")
  fun observeRecent(limit: Int = 200): Flow<List<SyncRunEntity>>

  @Query("SELECT * FROM sync_run ORDER BY startedAt DESC, id DESC LIMIT 1")
  suspend fun latest(): SyncRunEntity?

  @Query("SELECT COUNT(*) FROM sync_run")
  suspend fun count(): Int
}

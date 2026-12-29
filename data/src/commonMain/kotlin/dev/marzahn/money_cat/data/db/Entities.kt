package dev.marzahn.money_cat.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import dev.marzahn.money_cat.logic.model.AmountOrigin
import dev.marzahn.money_cat.logic.model.Direction
import dev.marzahn.money_cat.logic.model.IntervalUnit
import dev.marzahn.money_cat.logic.model.LinkSource
import dev.marzahn.money_cat.logic.model.ShiftRule
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month

enum class CategorySource { NONE, RULE, JEV, USER }

enum class ContractOrigin { DETECTED, MANUAL }

enum class SyncTrigger { SCHEDULED, MANUAL, FIRST, CONNECT, RAW }

enum class SyncRunOutcome { SUCCESS, SKIPPED, FAILED }

enum class ErrorType { RATE_LIMITED, UNAUTHORIZED, ACCESS_EXPIRED, NETWORK, HTTP, PARSE }

@Entity(tableName = "account", indices = [Index(value = ["providerAccountId"], unique = true)])
data class AccountEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val displayName: String,
  val sortCode: String?,
  val accountNumber: String?,
  val providerAccountId: String,
  val agreementId: String,
  val requisitionId: String,
  val accessExpiresAt: Instant,
  val cashAccountType: String?,
  val currency: String = "GBP",
)

@Entity(
  tableName = "balance",
  primaryKeys = ["accountId", "type"],
  foreignKeys = [ForeignKey(AccountEntity::class, ["id"], ["accountId"], onDelete = ForeignKey.CASCADE)],
)
data class BalanceEntity(
  val accountId: Long,
  val type: String,
  val amountPence: Long,
  val referenceDate: LocalDate?,
  val fetchedAt: Instant,
)

@Entity(
  tableName = "bank_transaction",
  foreignKeys = [
    ForeignKey(AccountEntity::class, ["id"], ["accountId"], onDelete = ForeignKey.CASCADE),
    ForeignKey(CategoryEntity::class, ["id"], ["categoryId"], onDelete = ForeignKey.RESTRICT),
  ],
  indices = [
    Index(value = ["accountId", "providerId"], unique = true),
    Index("bookingDate"),
    Index("cleanedText"),
    Index("categoryId"),
  ],
)
data class BankTransactionEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val accountId: Long,
  val providerId: String?,
  val bookingDate: LocalDate,
  val valueDate: LocalDate?,
  val amountPence: Long,
  val counterpartyRaw: String,
  val reference: String?,
  val merchantCategoryCode: String?,
  val cleanedText: String,
  val categoryId: Long? = null,
  val categorySource: CategorySource = CategorySource.NONE,
  val categoryNeedsReview: Boolean = false,
)

@Entity(
  tableName = "pending_transaction",
  primaryKeys = ["accountId", "pendingKey"],
  foreignKeys = [ForeignKey(AccountEntity::class, ["id"], ["accountId"], onDelete = ForeignKey.CASCADE)],
)
data class PendingTransactionEntity(
  val accountId: Long,
  val pendingKey: String,
  val date: LocalDate,
  val amountPence: Long,
  val counterpartyRaw: String,
  val reference: String?,
  val cleanedText: String,
)

@Entity(
  tableName = "contract",
  foreignKeys = [ForeignKey(CategoryEntity::class, ["id"], ["categoryId"], onDelete = ForeignKey.RESTRICT)],
  indices = [Index("categoryId")],
)
data class ContractEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val name: String,
  val categoryId: Long?,
  val direction: Direction,
  val isSalary: Boolean,
  val origin: ContractOrigin,
  val createdAt: Instant,
)

@Entity(
  tableName = "contract_part",
  foreignKeys = [ForeignKey(ContractEntity::class, ["id"], ["contractId"], onDelete = ForeignKey.CASCADE)],
  indices = [Index("contractId")],
)
data class ContractPartEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val contractId: Long,
  val label: String,
  val intervalCount: Int,
  val intervalUnit: IntervalUnit,
  val anchorDate: LocalDate,
  val dayOfMonth: Int?,
  val excludedMonths: Set<Month>,
  val shift: ShiftRule,
  val startDate: LocalDate,
  val endDate: LocalDate?,
  val amountAuto: Boolean = true,
)

@Entity(
  tableName = "amount_change",
  foreignKeys = [ForeignKey(ContractPartEntity::class, ["id"], ["partId"], onDelete = ForeignKey.CASCADE)],
  indices = [Index(value = ["partId", "effectiveFrom"], unique = true)],
)
data class AmountChangeEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val partId: Long,
  val effectiveFrom: LocalDate,
  val amountPence: Long,
  val origin: AmountOrigin,
)

@Entity(
  tableName = "occurrence_override",
  primaryKeys = ["partId", "nominalDate"],
  foreignKeys = [ForeignKey(ContractPartEntity::class, ["id"], ["partId"], onDelete = ForeignKey.CASCADE)],
)
data class OccurrenceOverrideEntity(
  val partId: Long,
  val nominalDate: LocalDate,
  val newDate: LocalDate?,
  val newAmountPence: Long?,
  val skipped: Boolean,
)

@Entity(
  tableName = "transaction_link",
  foreignKeys = [
    ForeignKey(BankTransactionEntity::class, ["id"], ["transactionId"], onDelete = ForeignKey.CASCADE),
    ForeignKey(ContractPartEntity::class, ["id"], ["partId"], onDelete = ForeignKey.CASCADE),
  ],
  indices = [Index("partId")],
)
data class TransactionLinkEntity(
  @PrimaryKey val transactionId: Long,
  val partId: Long,
  val source: LinkSource,
)

@Entity(
  tableName = "jev_match_rejection",
  primaryKeys = ["transactionId", "partId"],
  foreignKeys = [
    ForeignKey(BankTransactionEntity::class, ["id"], ["transactionId"], onDelete = ForeignKey.CASCADE),
    ForeignKey(ContractPartEntity::class, ["id"], ["partId"], onDelete = ForeignKey.CASCADE),
  ],
  indices = [Index("partId")],
)
data class JevMatchRejectionEntity(val transactionId: Long, val partId: Long)

@Entity(
  tableName = "excluded_transaction",
  primaryKeys = ["transactionId", "partId"],
  foreignKeys = [
    ForeignKey(BankTransactionEntity::class, ["id"], ["transactionId"], onDelete = ForeignKey.CASCADE),
    ForeignKey(ContractPartEntity::class, ["id"], ["partId"], onDelete = ForeignKey.CASCADE),
  ],
  indices = [Index("partId")],
)
data class ExcludedTransactionEntity(val transactionId: Long, val partId: Long)

@Entity(tableName = "suggestion", indices = [Index(value = ["fingerprint"], unique = true)])
data class SuggestionEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val fingerprint: String,
  val proposalJson: String,
  val basisTransactionIdsJson: String,
)

@Entity(tableName = "dismissed_suggestion")
data class DismissedSuggestionEntity(@PrimaryKey val fingerprint: String, val dismissedAt: Instant)

@Entity(tableName = "merchant_rule")
data class MerchantRuleEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val pattern: String,
  val displayName: String,
)

@Entity(tableName = "category")
data class CategoryEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val name: String,
  val icon: String,
  val isSeed: Boolean,
)

@Entity(
  tableName = "category_rule",
  foreignKeys = [ForeignKey(CategoryEntity::class, ["id"], ["categoryId"], onDelete = ForeignKey.RESTRICT)],
  indices = [Index("categoryId")],
)
data class CategoryRuleEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val pattern: String,
  val categoryId: Long,
)

@Entity(
  tableName = "category_guess",
  primaryKeys = ["cleanedText", "direction"],
  foreignKeys = [ForeignKey(CategoryEntity::class, ["id"], ["categoryId"], onDelete = ForeignKey.CASCADE)],
  indices = [Index("categoryId")],
)
data class CategoryGuessEntity(
  val cleanedText: String,
  val direction: Direction,
  val categoryId: Long,
  val confidence: Double,
  val guessedAt: Instant,
)

@Entity(
  tableName = "budget",
  foreignKeys = [ForeignKey(CategoryEntity::class, ["id"], ["categoryId"], onDelete = ForeignKey.RESTRICT)],
  indices = [Index(value = ["categoryId"], unique = true)],
)
data class BudgetEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val categoryId: Long,
  val monthlyAmountPence: Long,
)

@Entity(tableName = "planned_payment")
data class PlannedPaymentEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val name: String,
  val date: LocalDate,
  val amountPence: Long,
)

@Entity(tableName = "sync_run", indices = [Index("startedAt")])
data class SyncRunEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val startedAt: Instant,
  val finishedAt: Instant,
  val trigger: SyncTrigger,
  val outcome: SyncRunOutcome,
  val errorType: ErrorType? = null,
  val balancesCalls: Int = 0,
  val transactionsCalls: Int = 0,
  val detailsCalls: Int = 0,
  val newCount: Int = 0,
  val updatedCount: Int = 0,
  val httpStatus: Int? = null,
  val rateLimitRemaining: Int? = null,
  val rateLimitResetAt: Instant? = null,
  val note: String? = null,
)

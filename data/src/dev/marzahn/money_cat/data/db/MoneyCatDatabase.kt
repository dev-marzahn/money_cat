package dev.marzahn.money_cat.data.db

import androidx.room.ConstructedBy
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.RoomDatabaseConstructor
import androidx.room.Transactor
import androidx.room.TypeConverters
import androidx.room.immediateTransaction
import androidx.room.useWriterConnection
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

const val DATABASE_FILE = "money_cat.db"

@Database(
  entities = [
    AccountEntity::class,
    BalanceEntity::class,
    BankTransactionEntity::class,
    PendingTransactionEntity::class,
    ContractEntity::class,
    ContractPartEntity::class,
    AmountChangeEntity::class,
    OccurrenceOverrideEntity::class,
    TransactionLinkEntity::class,
    JevMatchRejectionEntity::class,
    ExcludedTransactionEntity::class,
    SuggestionEntity::class,
    DismissedSuggestionEntity::class,
    MerchantRuleEntity::class,
    CategoryEntity::class,
    CategoryRuleEntity::class,
    CategoryGuessEntity::class,
    BudgetEntity::class,
    PlannedPaymentEntity::class,
    SyncRunEntity::class,
  ],
  version = 1,
  exportSchema = true,
)
@TypeConverters(Converters::class)
@ConstructedBy(MoneyCatDatabaseConstructor::class)
abstract class MoneyCatDatabase : RoomDatabase() {
  abstract fun accountDao(): AccountDao

  abstract fun transactionDao(): TransactionDao

  abstract fun contractDao(): ContractDao

  abstract fun linkDao(): LinkDao

  abstract fun suggestionDao(): SuggestionDao

  abstract fun categoryDao(): CategoryDao

  abstract fun budgetDao(): BudgetDao

  abstract fun plannedPaymentDao(): PlannedPaymentDao

  abstract fun syncRunDao(): SyncRunDao

  suspend fun <T> write(block: suspend (Transactor) -> T): T =
    useWriterConnection { transactor -> transactor.immediateTransaction { block(transactor) } }
}

@Suppress("KotlinNoActualForExpect")
expect object MoneyCatDatabaseConstructor : RoomDatabaseConstructor<MoneyCatDatabase> {
  override fun initialize(): MoneyCatDatabase
}

val SEED_CATEGORIES = listOf(
  "Housing" to "home",
  "Utilities" to "bolt",
  "Council tax" to "account_balance",
  "Phone & internet" to "wifi",
  "Insurance" to "shield",
  "Subscriptions" to "subscriptions",
  "Groceries" to "shopping_cart",
  "Eating out" to "restaurant",
  "Transport" to "directions_bus",
  "Shopping" to "shopping_bag",
  "Health" to "favorite",
  "Income" to "payments",
  "Transfers" to "swap_horiz",
  "Cash" to "local_atm",
  "Other" to "category",
)

object SeedCallback : RoomDatabase.Callback() {
  override fun onCreate(connection: SQLiteConnection) {
    for ((name, icon) in SEED_CATEGORIES) {
      val escaped = name.replace("'", "''")
      connection.execSQL("INSERT INTO category (name, icon, isSeed) VALUES ('$escaped', '$icon', 1)")
    }
  }
}

package dev.marzahn.money_cat.demo

import dev.marzahn.money_cat.data.ai.Categoriser
import dev.marzahn.money_cat.data.db.AccountEntity
import dev.marzahn.money_cat.data.db.BalanceEntity
import dev.marzahn.money_cat.data.db.BankTransactionEntity
import dev.marzahn.money_cat.data.db.CategoryRuleEntity
import dev.marzahn.money_cat.data.db.MoneyCatDatabase
import dev.marzahn.money_cat.data.db.PendingTransactionEntity
import dev.marzahn.money_cat.data.db.SyncRunEntity
import dev.marzahn.money_cat.data.db.SyncRunOutcome
import dev.marzahn.money_cat.data.db.SyncTrigger
import dev.marzahn.money_cat.data.repo.SuggestionStore
import dev.marzahn.money_cat.data.sync.DEMO_ACCOUNT_ID
import dev.marzahn.money_cat.data.sync.LONDON
import dev.marzahn.money_cat.logic.calendar.HolidayCalendar
import dev.marzahn.money_cat.logic.calendar.nextWorkingDay
import dev.marzahn.money_cat.logic.calendar.previousWorkingDay
import dev.marzahn.money_cat.logic.text.DescriptionCleaner
import kotlin.random.Random
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.number
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn

class DemoData(
  private val db: MoneyCatDatabase,
  private val suggestions: SuggestionStore,
  private val calendar: HolidayCalendar,
  private val clock: Clock,
  private val categoriser: Categoriser,
) {
  suspend fun load() {
    val today = clock.todayIn(LONDON)
    val random = Random(42)
    val rows = mutableListOf<Triple<LocalDate, Long, String>>()
    fun add(date: LocalDate, pence: Long, counterparty: String) {
      if (date <= today) rows += Triple(date, pence, counterparty)
    }
    val start = LocalDate(today.year, today.month, 1).minus(14, DateTimeUnit.MONTH)
    for (m in 0..14) {
      val month = start.plus(m, DateTimeUnit.MONTH)
      val last = month.plus(1, DateTimeUnit.MONTH).minus(1, DateTimeUnit.DAY)
      add(calendar.previousWorkingDay(last), 265_000, "ACME LTD SALARY")
      add(calendar.nextWorkingDay(month), -95_000, "STANDING ORDER J SMITH")
      add(LocalDate(month.year, month.month, 10), -1_099, "DIRECT DEBIT NETFLIX.COM")
      add(calendar.nextWorkingDay(LocalDate(month.year, month.month, 22)), -1_800, "DIRECT DEBIT EE LIMITED")
      when (month.month.number) {
        4 -> add(calendar.nextWorkingDay(month), -26_000, "DIRECT DEBIT WANDSWORTH COUNCIL")
        2, 3 -> Unit
        else -> add(calendar.nextWorkingDay(month), -19_000, "DIRECT DEBIT WANDSWORTH COUNCIL")
      }
    }
    var gym = start.plus(3, DateTimeUnit.DAY)
    while (gym <= today) {
      add(gym, -3_499, "PUREGYM")
      gym = gym.plus(28, DateTimeUnit.DAY)
    }
    var shop = start.plus(1, DateTimeUnit.DAY)
    while (shop <= today) {
      add(shop, -(2_500L + random.nextLong(6_000)), "CARD PAYMENT TO TESCO STORES 2041 ON ${shop.day.toString().padStart(2, '0')}/${shop.month.number.toString().padStart(2, '0')}")
      if (random.nextInt(3) == 0) add(shop.plus(1, DateTimeUnit.DAY), -345, "CARD PAYMENT TO PRET A MANGER")
      shop = shop.plus(3 + random.nextInt(4), DateTimeUnit.DAY)
    }

    db.write {
      val accountId = db.accountDao().insert(
        AccountEntity(
          displayName = "Classic Account (demo)", sortCode = "309999", accountNumber = "00001234",
          providerAccountId = DEMO_ACCOUNT_ID, agreementId = "demo", requisitionId = "demo",
          accessExpiresAt = clock.now() + 80.days, cashAccountType = "CACC",
        ),
      )
      db.accountDao().insertBalances(listOf(BalanceEntity(accountId, "interimBooked", 184_025, today, clock.now())))
      rows.sortedBy { it.first }.forEachIndexed { index, (date, pence, counterparty) ->
        db.transactionDao().insertBooked(
          BankTransactionEntity(
            accountId = accountId, providerId = "demo-$index", bookingDate = date, valueDate = date,
            amountPence = pence, counterpartyRaw = counterparty, reference = null, merchantCategoryCode = null,
            cleanedText = DescriptionCleaner.clean(counterparty),
          ),
        )
      }
      db.transactionDao().replacePending(
        accountId,
        listOf(PendingTransactionEntity(accountId, "pending:0", today, -2_340, "TESCO STORES", null, "TESCO STORES")),
      )
      val groceries = db.categoryDao().categories().first { it.name == "Groceries" }.id
      db.categoryDao().insertCategoryRule(CategoryRuleEntity(pattern = "TESCO", categoryId = groceries))
      db.syncRunDao().insert(
        SyncRunEntity(startedAt = clock.now(), finishedAt = clock.now(), trigger = SyncTrigger.FIRST, outcome = SyncRunOutcome.SUCCESS, balancesCalls = 1, transactionsCalls = 1, newCount = rows.size, note = "demo data"),
      )
    }
    suggestions.replaceFromDetection(calendar, today)
    categoriser.categoriseAll()
  }
}

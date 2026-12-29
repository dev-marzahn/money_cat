package dev.marzahn.money_cat.data.sync

import dev.marzahn.money_cat.data.ai.Categoriser
import dev.marzahn.money_cat.data.bank.BankDataSource
import dev.marzahn.money_cat.data.bank.BankResult
import dev.marzahn.money_cat.data.bank.RateLimit
import dev.marzahn.money_cat.data.bank.RemoteTransaction
import dev.marzahn.money_cat.data.db.BalanceEntity
import dev.marzahn.money_cat.data.db.BankTransactionEntity
import dev.marzahn.money_cat.data.db.ErrorType
import dev.marzahn.money_cat.data.db.MoneyCatDatabase
import dev.marzahn.money_cat.data.db.PendingTransactionEntity
import dev.marzahn.money_cat.data.db.SyncRunEntity
import dev.marzahn.money_cat.data.db.SyncRunOutcome
import dev.marzahn.money_cat.data.db.SyncTrigger
import dev.marzahn.money_cat.data.db.TransactionLinkEntity
import dev.marzahn.money_cat.data.db.toBooked
import dev.marzahn.money_cat.data.db.toContracts
import dev.marzahn.money_cat.data.db.toOverride
import dev.marzahn.money_cat.data.repo.SuggestionStore
import dev.marzahn.money_cat.data.repo.refreshAutoAmounts
import dev.marzahn.money_cat.logic.calendar.HolidayCalendar
import dev.marzahn.money_cat.logic.matching.MatchContext
import dev.marzahn.money_cat.logic.matching.matchBooked
import dev.marzahn.money_cat.logic.model.PartId
import dev.marzahn.money_cat.logic.model.TransactionId
import dev.marzahn.money_cat.logic.text.DescriptionCleaner
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.todayIn

val LONDON: TimeZone = TimeZone.of("Europe/London")

const val DAILY_CALLS_PER_ENDPOINT = 4

val CALL_WINDOW = 24.hours

val MIN_REFRESH_GAP = 1.hours

fun budgetResetAt(runs: List<SyncRunEntity>, now: Instant): Instant =
  runs.filter { it.startedAt > now - CALL_WINDOW && reachedBank(it) }
    .minOfOrNull { it.startedAt }?.plus(CALL_WINDOW) ?: now

private fun reachedBank(run: SyncRunEntity): Boolean {
  val notSent = run.errorType == ErrorType.UNAUTHORIZED || run.errorType == ErrorType.NETWORK
  return if (notSent) run.transactionsCalls > 0 else run.balancesCalls > 0 || run.transactionsCalls > 0
}

const val REFETCH_OVERLAP_DAYS = 7

sealed interface SyncOutcome {
  data class Success(val newCount: Int, val updatedCount: Int) : SyncOutcome

  data class Skipped(val reason: SkipReason, val until: Instant? = null) : SyncOutcome

  data class Failed(val errorType: ErrorType) : SyncOutcome
}

enum class SkipReason { NO_ACCOUNT, DAILY_BUDGET, DEMO, RECENTLY_UPDATED }

data class RefreshStatus(val readsLeft: Int, val lastUpdated: Instant?, val possibleFrom: Instant?)

const val DEMO_ACCOUNT_ID = "demo-account"

class SyncService(
  private val db: MoneyCatDatabase,
  private val bank: BankDataSource,
  private val clock: Clock,
  private val categoriser: Categoriser,
  private val suggestions: SuggestionStore,
  private val calendar: HolidayCalendar = HolidayCalendar(),
) {
  private val mutex = Mutex()

  suspend fun sync(trigger: SyncTrigger): SyncOutcome = mutex.withLock {
    val startedAt = clock.now()
    fun skipped(note: String) =
      SyncRunEntity(startedAt = startedAt, finishedAt = clock.now(), trigger = trigger, outcome = SyncRunOutcome.SKIPPED, note = note)

    val account = db.accountDao().current()
      ?: return record(skipped("no account"), SyncOutcome.Skipped(SkipReason.NO_ACCOUNT))
    if (account.providerAccountId == DEMO_ACCOUNT_ID) return SyncOutcome.Skipped(SkipReason.DEMO)

    val last = if (trigger == SyncTrigger.MANUAL || trigger == SyncTrigger.SCHEDULED) db.syncRunDao().latestSuccess() else null
    if (last != null && startedAt - last.startedAt < MIN_REFRESH_GAP) {
      return SyncOutcome.Skipped(SkipReason.RECENTLY_UPDATED, until = last.startedAt + MIN_REFRESH_GAP)
    }
    val bankLeft = last?.rateLimitRemaining?.takeIf { last.rateLimitResetAt?.let { it > startedAt } == true }
    if (bankLeft != null && bankLeft <= (if (trigger == SyncTrigger.SCHEDULED) 1 else 0)) {
      return record(skipped("daily budget"), SyncOutcome.Skipped(SkipReason.DAILY_BUDGET))
    }

    val calls = callsInWindow()
    val limit = if (trigger == SyncTrigger.SCHEDULED) DAILY_CALLS_PER_ENDPOINT - 1 else DAILY_CALLS_PER_ENDPOINT
    if (calls.balances >= limit || calls.transactions >= limit) {
      return record(skipped("daily budget"), SyncOutcome.Skipped(SkipReason.DAILY_BUDGET))
    }

    val balances = bank.balances(account.providerAccountId, account.currency)
    if (balances !is BankResult.Ok) return failed(startedAt, trigger, balances, balancesCalls = 1, transactionsCalls = 0)

    val from = db.transactionDao().latestBookingDate(account.id)?.minus(REFETCH_OVERLAP_DAYS, DateTimeUnit.DAY)
    val transactions = bank.transactions(account.providerAccountId, from, null, account.currency)
    if (transactions !is BankResult.Ok) return failed(startedAt, trigger, transactions, balancesCalls = 1, transactionsCalls = 1)

    val fetchedAt = clock.now()
    val (newCount, updatedCount) = db.write {
      val accountDao = db.accountDao()
      accountDao.deleteBalances(account.id)
      accountDao.insertBalances(
        balances.value.map { BalanceEntity(account.id, it.type, it.amount.value, it.referenceDate, fetchedAt) },
      )
      val counts = upsertBooked(account.id, transactions.value.booked)
      reclean()
      db.transactionDao().replacePending(account.id, pendingRows(account.id, transactions.value.pending))
      matchClear()
      counts
    }

    val detectionNote = try {
      suggestions.replaceFromDetection(calendar, clock.todayIn(LONDON))
      null
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      "detection failed: ${e::class.simpleName}"
    }

    val rateLimit = transactions.rateLimit ?: balances.rateLimit
    record(
      SyncRunEntity(
        startedAt = startedAt,
        finishedAt = clock.now(),
        trigger = trigger,
        outcome = SyncRunOutcome.SUCCESS,
        balancesCalls = 1,
        transactionsCalls = 1,
        newCount = newCount,
        updatedCount = updatedCount,
        httpStatus = 200,
        rateLimitRemaining = rateLimit?.remaining,
        rateLimitResetAt = rateLimit?.resetAt,
        note = detectionNote,
      ),
      SyncOutcome.Success(newCount, updatedCount),
    )
  }

  suspend fun rawFetch(): Pair<BankResult<*>, BankResult<*>>? = mutex.withLock {
    val startedAt = clock.now()
    val account = db.accountDao().current() ?: return null
    val calls = callsInWindow()
    if (calls.balances >= DAILY_CALLS_PER_ENDPOINT || calls.transactions >= DAILY_CALLS_PER_ENDPOINT) return null
    val balances = bank.balances(account.providerAccountId, account.currency)
    val transactions = bank.transactions(account.providerAccountId, null, null, account.currency)
    val failure = listOf(balances, transactions).firstOrNull { it !is BankResult.Ok }
    db.syncRunDao().insert(
      SyncRunEntity(
        startedAt = startedAt,
        finishedAt = clock.now(),
        trigger = SyncTrigger.RAW,
        outcome = if (failure == null) SyncRunOutcome.SUCCESS else SyncRunOutcome.FAILED,
        errorType = failure?.let(::errorTypeOf),
        balancesCalls = 1,
        transactionsCalls = 1,
        rateLimitRemaining = (transactions as? BankResult.Ok)?.rateLimit?.remaining,
        rateLimitResetAt = (transactions as? BankResult.Ok)?.rateLimit?.resetAt,
      ),
    )
    balances to transactions
  }

  suspend fun refreshStatus(): RefreshStatus {
    val now = clock.now()
    val calls = callsInWindow()
    val last = db.syncRunDao().latestSuccess()
    val bankLeft = last?.rateLimitRemaining?.takeIf { last.rateLimitResetAt?.let { it > now } == true }
    val left = minOf(DAILY_CALLS_PER_ENDPOINT - maxOf(calls.balances, calls.transactions), bankLeft ?: Int.MAX_VALUE).coerceAtLeast(0)
    val possibleFrom = when {
      last != null && now - last.startedAt < MIN_REFRESH_GAP -> last.startedAt + MIN_REFRESH_GAP
      left == 0 -> maxOf(budgetResetAt(db.syncRunDao().recent(), now), last?.rateLimitResetAt?.takeIf { bankLeft == 0 } ?: now)
      else -> null
    }
    return RefreshStatus(left, last?.finishedAt, possibleFrom)
  }

  suspend fun callsInWindow() = db.syncRunDao().callsSince(clock.now() - CALL_WINDOW)

  suspend fun recleanDescriptions(): Int = db.write { reclean() }

  private suspend fun reclean(): Int {
    val dao = db.transactionDao()
    return dao.allBooked().count { row ->
      val cleaned = DescriptionCleaner.clean(row.counterpartyRaw)
      (cleaned != row.cleanedText).also { changed -> if (changed) dao.updateCleanedText(row.id, cleaned) }
    }
  }

  private suspend fun upsertBooked(accountId: Long, booked: List<RemoteTransaction>): Pair<Int, Int> {
    val dao = db.transactionDao()
    var created = 0
    var updated = 0
    val newRows = mutableListOf<BankTransactionEntity>()
    for ((remote, providerId) in withProviderIds(booked)) {
      val cleaned = DescriptionCleaner.clean(remote.counterparty)
      val existing = dao.findBookedByProviderId(accountId, providerId)
      if (existing != null) {
        dao.updateBankColumns(
          existing.id, remote.bookingDate, remote.valueDate, remote.amount.value, remote.counterparty,
          remote.reference, remote.merchantCategoryCode, cleaned,
        )
        updated++
      } else {
        val row = BankTransactionEntity(
          accountId = accountId,
          providerId = providerId,
          bookingDate = remote.bookingDate,
          valueDate = remote.valueDate,
          amountPence = remote.amount.value,
          counterpartyRaw = remote.counterparty,
          reference = remote.reference,
          merchantCategoryCode = remote.merchantCategoryCode,
          cleanedText = cleaned,
        )
        newRows += row.copy(id = dao.insertBooked(row))
        created++
      }
    }
    categoriser.applyRules(newRows)
    return created to updated
  }

  private suspend fun matchClear() {
    val contractDao = db.contractDao()
    val contracts = toContracts(contractDao.contracts(), contractDao.parts(), contractDao.amountChanges())
    if (contracts.isEmpty()) return
    val linkDao = db.linkDao()
    val linked = linkDao.linked().groupBy({ PartId(it.partId) }, { it.toBooked() })
    val unlinked = db.transactionDao().unlinkedBooked().map { it.toBooked() }
    val rejections = linkDao.neverMatch().map { TransactionId(it.transactionId) to PartId(it.partId) }.toSet()
    val result = matchBooked(
      unlinked,
      MatchContext(contracts, contractDao.overrides().map { it.toOverride() }, linked, calendar),
      rejections,
    )
    linkDao.upsert(result.clear.map { TransactionLinkEntity(it.transactionId.value, it.partId.value, it.source) })
    refreshAutoAmounts(db, result.clear.map { it.partId.value }.toSet())
  }

  private suspend fun failed(
    startedAt: Instant,
    trigger: SyncTrigger,
    result: BankResult<*>,
    balancesCalls: Int,
    transactionsCalls: Int,
  ): SyncOutcome {
    val errorType = errorTypeOf(result)
    val rateLimit: RateLimit? = (result as? BankResult.RateLimited)?.rateLimit
    return record(
      SyncRunEntity(
        startedAt = startedAt,
        finishedAt = clock.now(),
        trigger = trigger,
        outcome = SyncRunOutcome.FAILED,
        errorType = errorType,
        balancesCalls = balancesCalls,
        transactionsCalls = transactionsCalls,
        httpStatus = (result as? BankResult.Http)?.status ?: if (result is BankResult.RateLimited) 429 else null,
        rateLimitRemaining = rateLimit?.remaining,
        rateLimitResetAt = (result as? BankResult.RateLimited)?.resetAt,
        note = (result as? BankResult.Parse)?.message?.take(200),
      ),
      SyncOutcome.Failed(errorType),
    )
  }

  private suspend fun record(run: SyncRunEntity, outcome: SyncOutcome): SyncOutcome {
    db.syncRunDao().insert(run)
    db.syncRunDao().pruneSyncRuns()
    return outcome
  }
}

fun errorTypeOf(result: BankResult<*>): ErrorType = when (result) {
  is BankResult.Ok -> error("not an error")
  is BankResult.RateLimited -> ErrorType.RATE_LIMITED
  BankResult.Unauthorized -> ErrorType.UNAUTHORIZED
  BankResult.AccessExpired -> ErrorType.ACCESS_EXPIRED
  is BankResult.Network -> ErrorType.NETWORK
  is BankResult.Http -> ErrorType.HTTP
  is BankResult.Parse -> ErrorType.PARSE
}

internal fun withProviderIds(booked: List<RemoteTransaction>): List<Pair<RemoteTransaction, String>> {
  val seen = mutableMapOf<String, Int>()
  return booked.map { remote ->
    remote.providerId?.let { return@map remote to it }
    val base = "nokey:${remote.bookingDate}:${remote.amount.value}:${remote.counterparty}"
    val index = seen.getOrElse(base) { 0 }
    seen[base] = index + 1
    remote to "$base:$index"
  }
}

internal fun pendingRows(accountId: Long, pending: List<RemoteTransaction>): List<PendingTransactionEntity> {
  val used = mutableSetOf<String>()
  return pending.mapIndexed { index, remote ->
    val key = remote.providerId?.takeIf { used.add(it) } ?: "pending:$index"
    PendingTransactionEntity(
      accountId = accountId,
      pendingKey = key,
      date = remote.bookingDate,
      amountPence = remote.amount.value,
      counterpartyRaw = remote.counterparty,
      reference = remote.reference,
      cleanedText = DescriptionCleaner.clean(remote.counterparty),
    )
  }
}

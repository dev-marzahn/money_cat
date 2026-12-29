package dev.marzahn.money_cat.cli

import dev.marzahn.money_cat.data.ai.Categoriser
import dev.marzahn.money_cat.data.ai.MatchResolver
import dev.marzahn.money_cat.data.bank.BankResult
import dev.marzahn.money_cat.data.bank.LLOYDS_INSTITUTION_ID
import dev.marzahn.money_cat.data.bank.SANDBOX_INSTITUTION_ID
import dev.marzahn.money_cat.data.db.MoneyCatDatabase
import dev.marzahn.money_cat.data.db.SyncTrigger
import dev.marzahn.money_cat.data.di.dataModule
import dev.marzahn.money_cat.data.di.jvmPlatformModule
import dev.marzahn.money_cat.data.repo.ContractRepository
import dev.marzahn.money_cat.data.repo.ForecastRepository
import dev.marzahn.money_cat.data.repo.SuggestionStore
import dev.marzahn.money_cat.data.sync.ConnectionService
import dev.marzahn.money_cat.data.sync.SyncOutcome
import dev.marzahn.money_cat.data.sync.SyncService
import dev.marzahn.money_cat.logic.calendar.HolidayCalendar
import dev.marzahn.money_cat.logic.forecast.RowKind
import dev.marzahn.money_cat.logic.model.LAST_DAY_OF_MONTH
import dev.marzahn.money_cat.logic.model.Pence
import dev.marzahn.money_cat.data.sync.LONDON
import java.io.File
import kotlin.system.exitProcess
import kotlin.time.Clock
import kotlinx.datetime.todayIn
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.koin.core.Koin
import org.koin.core.context.startKoin

const val CLI_DATABASE = "cli/out/money_cat.db"

const val CLI_REDIRECT = "http://localhost/money_cat/callback"

private const val USAGE = """Usage: ./gradlew :cli:run --args="<command>"
  connect [--sandbox] [--account <index>]  connect the bank (Lloyds, or the GoCardless sandbox)
  sync                                     run one sync
  raw                                      one balances and one transactions call, saved to cli/out/raw/
  pending-check <snapshotA> <snapshotB>    do pending IDs in A reappear as booked IDs in B?
  detect                                   print contract suggestions
  accept-all                               accept every open suggestion
  categorise                               categorise uncategorised transactions
  forecast [--days N]                      print the forecast (default 60 days)"""

fun main(args: Array<String>) {
  val ok = try {
    runBlocking { run(args.toList()) }
  } catch (e: IllegalArgumentException) {
    System.err.println(e.message)
    System.err.println(USAGE)
    false
  }
  exitProcess(if (ok) 0 else 1)
}

private suspend fun run(args: List<String>): Boolean {
  val command = args.firstOrNull() ?: throw IllegalArgumentException("No command.")
  if (command == "pending-check") return pendingCheck(args.drop(1))
  val koin = startKoin { modules(dataModule, jvmPlatformModule(CLI_DATABASE) { install(RawRecorder) }) }.koin
  try {
    return when (command) {
      "connect" -> connect(koin, args.drop(1))
      "sync" -> sync(koin)
      "raw" -> raw(koin)
      "detect" -> detect(koin)
      "accept-all" -> acceptAll(koin)
      "categorise" -> categorise(koin)
      "forecast" -> forecast(koin, option(args, "--days")?.toIntOrNull() ?: 60)
      else -> throw IllegalArgumentException("Unknown command: $command")
    }
  } finally {
    koin.get<MoneyCatDatabase>().close()
  }
}

private fun option(args: List<String>, name: String): String? = args.indexOf(name).takeIf { it >= 0 }?.let { args.getOrNull(it + 1) }

private suspend fun connect(koin: Koin, args: List<String>): Boolean {
  val connection = koin.get<ConnectionService>()
  val institution = if ("--sandbox" in args) SANDBOX_INSTITUTION_ID else LLOYDS_INSTITUTION_ID
  val link = when (val result = connection.start(institution, CLI_REDIRECT)) {
    is BankResult.Ok -> result.value
    else -> return fail("Could not start the connection: $result")
  }
  println("Open this link, sign in, then paste the address you are sent back to (or just its ref):")
  println(link)
  val pasted = readlnOrNull()?.trim().orEmpty()
  val ref = Regex("""[?&]ref=([^&#\s]+)""").find(pasted)?.groupValues?.get(1) ?: pasted
  val accounts = when (val result = connection.complete(ref)) {
    null -> return fail("That ref does not match this connection.")
    is BankResult.Ok -> result.value
    else -> return fail("Could not read the accounts: $result")
  }
  if (accounts.isEmpty()) return fail("No accounts were shared.")
  accounts.forEachIndexed { i, a ->
    println("[$i] ${a.displayName} · ${a.cashAccountType ?: "?"} · ****${a.accountNumber?.takeLast(4) ?: "????"}")
  }
  val index = option(args, "--account")?.toIntOrNull() ?: if (accounts.size == 1) 0 else {
    print("Account number: ")
    readlnOrNull()?.trim()?.toIntOrNull() ?: return fail("No account chosen.")
  }
  val account = accounts.getOrNull(index) ?: return fail("No account $index.")
  return report(connection.choose(account))
}

private suspend fun sync(koin: Koin) = report(koin.get<SyncService>().sync(SyncTrigger.MANUAL))

private fun report(outcome: SyncOutcome): Boolean {
  println(
    when (outcome) {
      is SyncOutcome.Success -> "Synced: ${outcome.newCount} new, ${outcome.updatedCount} updated."
      is SyncOutcome.Skipped -> "Skipped: ${outcome.reason}."
      is SyncOutcome.Failed -> "Failed: ${outcome.errorType}."
    },
  )
  return outcome !is SyncOutcome.Failed
}

private suspend fun raw(koin: Koin): Boolean {
  val (balances, transactions) = koin.get<SyncService>().rawFetch()
    ?: return fail("No account connected, or today's bank calls are used up.")
  println("balances: ${summary(balances)}; transactions: ${summary(transactions)}; saved under ${RAW_DIR.path}/")
  return balances is BankResult.Ok && transactions is BankResult.Ok
}

private fun summary(result: BankResult<*>) = if (result is BankResult.Ok) "ok, rate limit ${result.rateLimit ?: "not sent"}" else result.toString()

private suspend fun detect(koin: Koin): Boolean {
  val recleaned = koin.get<SyncService>().recleanDescriptions()
  if (recleaned > 0) println("Re-cleaned $recleaned descriptions.")
  val today = koin.get<Clock>().todayIn(LONDON)
  val suggestions = koin.get<SuggestionStore>().replaceFromDetection(koin.get<HolidayCalendar>(), today)
  if (suggestions.isEmpty()) println("No suggestions.")
  for ((id, s) in suggestions) {
    println("#${id.value} ${s.contract.name} (${s.contract.direction}, ${s.basis.size} payments)")
    for (part in s.contract.parts) {
      val sch = part.schedule
      println(
        "    ${part.label}: every ${sch.intervalCount} ${sch.intervalUnit}, " +
          "day ${sch.dayOfMonth?.let { if (it == LAST_DAY_OF_MONTH) "last" else "$it" } ?: "-"}, " +
          "excluded ${sch.excludedMonths.ifEmpty { "none" }}, shift ${sch.shift}, anchor ${sch.anchor}, ${money(part.currentAmount)}",
      )
    }
  }
  return true
}

private suspend fun acceptAll(koin: Koin): Boolean {
  val store = koin.get<SuggestionStore>()
  val repo = koin.get<ContractRepository>()
  val all = store.all()
  all.forEach { repo.acceptSuggestion(it.id) }
  println("Accepted ${all.size} suggestions.")
  return true
}

private suspend fun categorise(koin: Koin): Boolean {
  val result = koin.get<Categoriser>().categoriseAll()
  val links = koin.get<MatchResolver>().resolve()
  println("Categorised: ${result.byRule} by rule, ${result.byGuess} by guess; ${result.jevCalls} Jev calls; $links Jev links.")
  return true
}

private suspend fun forecast(koin: Koin, days: Int): Boolean {
  val forecast = koin.get<ForecastRepository>().once()
  val s = forecast.summary
  println("Lowest balance ${money(s.lowestBalance)} on ${s.lowestBalanceDate}")
  if (s.nextSalary != null) println("Next salary ${s.nextSalary} (${s.daysLeft} days), money left ${s.moneyLeft?.let(::money)}")
  for (day in forecast.days.take(days)) {
    if (day.rows.isEmpty()) continue
    println("${day.date}  ${money(day.endBalance)}")
    for (row in day.rows) {
      val flag = when (row.kind) {
        RowKind.OVERDUE -> " (overdue)"
        RowKind.PENDING -> " (pending)"
        else -> ""
      }
      println("    ${money(row.amount).padStart(12)}  ${row.label}$flag")
    }
  }
  return true
}

private fun pendingCheck(args: List<String>): Boolean {
  require(args.size == 2) { "pending-check needs two saved transaction files." }
  fun load(path: String): JsonObject = Json.parseToJsonElement(File(path).readText()).jsonObject["transactions"]!!.jsonObject
  fun ids(list: JsonObject, key: String) = list[key]?.jsonArray.orEmpty().map { it.jsonObject }
  val a = load(args[0])
  val b = load(args[1])
  val pendingA = ids(a, "pending")
  val bookedB = ids(b, "booked")
  fun id(o: JsonObject, key: String) = o[key]?.jsonPrimitive?.content
  val bookedInternal = bookedB.mapNotNull { id(it, "internalTransactionId") }.toSet()
  val bookedTransaction = bookedB.mapNotNull { id(it, "transactionId") }.toSet()
  val withId = pendingA.count { id(it, "internalTransactionId") != null || id(it, "transactionId") != null }
  val reappearInternal = pendingA.count { id(it, "internalTransactionId") in bookedInternal }
  val reappearTransaction = pendingA.count { id(it, "transactionId") in bookedTransaction }
  println("Pending in A: ${pendingA.size}, with an ID: $withId")
  println("Reappear in B's booked by internalTransactionId: $reappearInternal, by transactionId: $reappearTransaction")
  return true
}

private fun fail(message: String): Boolean {
  System.err.println(message)
  return false
}

fun money(p: Pence): String {
  val abs = kotlin.math.abs(p.value)
  val pounds = "%,d".format(java.util.Locale.UK, abs / 100)
  return "${if (p.value < 0) "−" else ""}£$pounds.${(abs % 100).toString().padStart(2, '0')}"
}

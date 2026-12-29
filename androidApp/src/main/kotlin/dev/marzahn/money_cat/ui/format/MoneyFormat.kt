package dev.marzahn.money_cat.ui.format

import dev.marzahn.money_cat.logic.model.Pence
import dev.marzahn.money_cat.logic.model.parsePence
import dev.marzahn.money_cat.logic.model.toDecimalString
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.toJavaLocalDate

private val UK = Locale.UK
private val dayFormat = DateTimeFormatter.ofPattern("EEE d MMM", UK)
private val monthFormat = DateTimeFormatter.ofPattern("MMMM yyyy", UK)
private val monthNameFormat = DateTimeFormatter.ofPattern("MMMM", UK)
private val dayYearFormat = DateTimeFormatter.ofPattern("EEE d MMM yyyy", UK)

fun formatMoney(pence: Pence): String {
  val text = NumberFormat.getCurrencyInstance(UK).format(BigDecimal.valueOf(pence.value, 2).abs())
  return if (pence.value < 0) "−$text" else text
}

fun formatWholePounds(pence: Pence): String {
  val format = NumberFormat.getCurrencyInstance(UK).apply {
    maximumFractionDigits = 0
    roundingMode = RoundingMode.FLOOR
  }
  val text = format.format(BigDecimal.valueOf(pence.value, 2).abs())
  return if (pence.value < 0) "−$text" else text
}

fun formatSignedMoney(pence: Pence): String = if (pence.value > 0) "+${formatMoney(pence)}" else formatMoney(pence)

fun editableMoney(pence: Pence): String = Pence(kotlin.math.abs(pence.value)).toDecimalString()

fun formatDay(date: LocalDate): String = date.toJavaLocalDate().format(dayFormat)

fun formatMonth(date: LocalDate): String = date.toJavaLocalDate().format(monthFormat)

fun formatMonthName(date: LocalDate): String = date.toJavaLocalDate().format(monthNameFormat)

fun formatDayWithYear(date: LocalDate): String = date.toJavaLocalDate().format(dayYearFormat)

fun relativeDay(date: LocalDate, today: LocalDate): String {
  val days = today.daysUntil(date)
  return when {
    days == 0 -> "Today"
    days == 1 -> "Tomorrow"
    days == -1 -> "Yesterday"
    days > 1 -> "In $days days"
    else -> "${-days} days ago"
  }
}

fun parseMoney(text: String): Pence? =
  parsePence(text.trim().removePrefix("£").replace(",", ""))?.takeIf { it.value >= 0 && !text.trim().startsWith("+") }

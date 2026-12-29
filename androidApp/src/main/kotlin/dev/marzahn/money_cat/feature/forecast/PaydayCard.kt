package dev.marzahn.money_cat.feature.forecast

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import dev.marzahn.money_cat.R
import dev.marzahn.money_cat.logic.forecast.Forecast
import dev.marzahn.money_cat.logic.forecast.LowBalanceWarning
import dev.marzahn.money_cat.logic.model.Pence
import dev.marzahn.money_cat.ui.components.Balance
import dev.marzahn.money_cat.ui.components.BalanceChart
import dev.marzahn.money_cat.ui.components.Eyebrow
import dev.marzahn.money_cat.ui.components.HeroAmount
import dev.marzahn.money_cat.ui.components.HeroBand
import dev.marzahn.money_cat.ui.components.StatusChip
import dev.marzahn.money_cat.ui.components.Tone
import dev.marzahn.money_cat.ui.format.formatDay
import dev.marzahn.money_cat.ui.format.formatMoney
import dev.marzahn.money_cat.ui.format.formatWholePounds
import dev.marzahn.money_cat.ui.theme.MoneyCat
import kotlinx.datetime.LocalDate

data class Verdict(val text: String, val tone: Tone, val icon: Int)

private const val CHART_DAYS = 30

fun verdict(warning: LowBalanceWarning?, threshold: Pence, today: LocalDate?, daysToPayday: Int?): Verdict {
  val limit = formatMoney(threshold)
  return when {
    warning != null && today != null && warning.from <= today -> Verdict("Below $limit today", Tone.Warning, R.drawable.ic_warning)
    warning != null -> Verdict("Below $limit from ${formatDay(warning.from)}", Tone.Warning, R.drawable.ic_trending_down)
    daysToPayday != null && daysToPayday <= CHART_DAYS -> Verdict("Stays above $limit until payday", Tone.Income, R.drawable.ic_check_circle)
    else -> Verdict("Stays above $limit for the next $CHART_DAYS days", Tone.Income, R.drawable.ic_check_circle)
  }
}

@Composable
fun PaydayCard(forecast: Forecast, threshold: Pence, balanceNow: Pence, overdueCount: Int, overlap: Boolean) {
  val summary = forecast.summary
  val today = forecast.days.firstOrNull()?.date
  val payday = summary.nextSalary
  val left = summary.moneyLeft
  val hasPayday = payday != null && left != null
  val days = summary.daysLeft ?: 0
  val chartDays = if (hasPayday && days in 1..CHART_DAYS * 2) days + 1 else CHART_DAYS + 1
  val balances = remember(forecast) { forecast.days.take(chartDays).map { it.endBalance } }
  val verdict = verdict(forecast.lowBalance, threshold, today, if (hasPayday) days else null)
  HeroBand(overlap = overlap) {
    if (hasPayday) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Eyebrow("Left until payday", Modifier.weight(1f))
        StatusChip(if (days == 0) "Payday today" else formatDay(payday!!), tone = Tone.Primary, icon = R.drawable.ic_event)
      }
      HeroAmount(left!!)
      val perDay = if (days > 0 && left.value > 0) " · about ${formatWholePounds(Pence(left.value / days))} a day" else ""
      Text(
        if (days == 0) "Your salary is due today" else "$days ${if (days == 1) "day" else "days"} to go$perDay",
        style = MaterialTheme.typography.bodyMedium,
      )
    } else {
      Eyebrow("Balance now")
      HeroAmount(balanceNow)
    }
    FlowRow(
      Modifier.padding(top = MoneyCat.spacing.s),
      horizontalArrangement = Arrangement.spacedBy(MoneyCat.spacing.s),
      verticalArrangement = Arrangement.spacedBy(MoneyCat.spacing.s),
    ) {
      StatusChip(verdict.text, tone = verdict.tone, icon = verdict.icon, prominent = true)
      if (overdueCount > 0) StatusChip("$overdueCount overdue", tone = Tone.Warning, icon = R.drawable.ic_warning, prominent = true)
    }
    if (balances.size > 1) {
      val end = forecast.days[balances.lastIndex].date
      BalanceChart(
        balances = balances,
        threshold = threshold,
        startLabel = "Today",
        endLabel = if (hasPayday && end == payday) "Payday · ${formatDay(end)}" else formatDay(end),
        description = "Balance from ${formatMoney(balances.first())} today to ${formatMoney(balances.last())} on ${formatDay(end)}, " +
          "lowest ${formatMoney(summary.lowestBalance)} on ${formatDay(summary.lowestBalanceDate)}.",
        modifier = Modifier.padding(top = MoneyCat.spacing.l),
      )
    }
    Row(
      Modifier.fillMaxWidth().padding(top = MoneyCat.spacing.m),
      horizontalArrangement = Arrangement.spacedBy(MoneyCat.spacing.l),
    ) {
      if (hasPayday) Figure("Balance now", balanceNow, note = null, Modifier.weight(1f))
      Figure("Lowest in 30 days", summary.lowestBalance, note = formatDay(summary.lowestBalanceDate), Modifier.weight(1.4f))
    }
    if (!hasPayday) {
      Text(
        "Mark a contract as your salary to see what's left until payday.",
        style = MaterialTheme.typography.bodySmall,
        modifier = Modifier.padding(top = MoneyCat.spacing.s),
      )
    }
  }
}

@Composable
private fun Figure(label: String, amount: Pence, note: String?, modifier: Modifier = Modifier) {
  Column(modifier) {
    Eyebrow(label)
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(MoneyCat.spacing.s)) {
      Balance(amount, style = MoneyCat.amounts.medium)
      if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = MoneyCat.spacing.xxs))
    }
  }
}

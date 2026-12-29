package dev.marzahn.money_cat.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.marzahn.money_cat.R
import dev.marzahn.money_cat.data.db.SyncRunOutcome
import dev.marzahn.money_cat.data.db.SyncTrigger
import dev.marzahn.money_cat.data.sync.LONDON
import dev.marzahn.money_cat.ui.components.EmptyState
import dev.marzahn.money_cat.ui.components.GroupPosition
import dev.marzahn.money_cat.ui.components.IconBadge
import dev.marzahn.money_cat.ui.components.ListRow
import dev.marzahn.money_cat.ui.components.MoneyTopBar
import dev.marzahn.money_cat.ui.components.SectionHeader
import dev.marzahn.money_cat.ui.components.StatusChip
import dev.marzahn.money_cat.ui.components.Tone
import dev.marzahn.money_cat.ui.format.formatDay
import dev.marzahn.money_cat.ui.theme.MoneyCat
import kotlinx.datetime.toLocalDateTime
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun SyncLogScreen(onBack: () -> Unit, vm: SettingsViewModel = koinViewModel()) {
  val runs by vm.syncLog.collectAsStateWithLifecycle()
  Scaffold(topBar = { MoneyTopBar("Sync log", onBack = onBack) }) { padding ->
    LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(bottom = MoneyCat.spacing.xl)) {
      if (runs.isEmpty()) {
        item { EmptyState("No syncs yet", "Each bank refresh, scheduled or pulled, is listed here with the calls it made.") }
        return@LazyColumn
      }
      item { SectionHeader(if (runs.size == 1) "Last run" else "Last ${runs.size} runs", supporting = "Banks allow about 4 reads a day per endpoint") }
      itemsIndexed(runs, key = { _, r -> r.id }) { i, run ->
        val time = run.startedAt.toLocalDateTime(LONDON)
        val clock = "${time.hour.toString().padStart(2, '0')}:${time.minute.toString().padStart(2, '0')}"
        val (icon, tone) = when (run.outcome) {
          SyncRunOutcome.SUCCESS -> R.drawable.ic_check_circle to Tone.Income
          SyncRunOutcome.SKIPPED -> R.drawable.ic_schedule to Tone.Neutral
          SyncRunOutcome.FAILED -> R.drawable.ic_error to Tone.Error
        }
        ListRow(
          headline = "${formatDay(time.date)}, $clock",
          supporting = "${run.newCount} new, ${run.updatedCount} updated · calls: ${run.balancesCalls} balances, " +
            "${run.transactionsCalls} transactions, ${run.detailsCalls} details" +
            (run.rateLimitRemaining?.let { " · $it left at the bank" } ?: "") + (run.note?.let { " · $it" } ?: ""),
          supportingContent = {
            Row(horizontalArrangement = Arrangement.spacedBy(MoneyCat.spacing.xs)) {
              StatusChip(triggerLabel(run.trigger), tone = Tone.Secondary)
              run.errorType?.let { StatusChip(it.name.lowercase().replace('_', ' '), tone = Tone.Error) }
            }
          },
          leading = { IconBadge(icon, tone = tone) },
          position = GroupPosition(i, runs.size),
        )
      }
    }
  }
}

private fun triggerLabel(trigger: SyncTrigger) = when (trigger) {
  SyncTrigger.SCHEDULED -> "Scheduled"
  SyncTrigger.MANUAL -> "Pulled"
  SyncTrigger.FIRST -> "First sync"
  SyncTrigger.CONNECT -> "Connect"
  SyncTrigger.RAW -> "Raw"
}

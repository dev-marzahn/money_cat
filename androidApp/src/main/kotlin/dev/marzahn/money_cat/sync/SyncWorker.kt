package dev.marzahn.money_cat.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dev.marzahn.money_cat.data.db.SyncTrigger
import dev.marzahn.money_cat.data.sync.SyncOutcome
import dev.marzahn.money_cat.data.sync.SyncService
import dev.marzahn.money_cat.notify.Notifications
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params), KoinComponent {
  private val sync: SyncService by inject()
  private val notifications: Notifications by inject()
  private val scheduler: SyncScheduler by inject()

  override suspend fun doWork(): Result {
    val outcome = sync.sync(SyncTrigger.SCHEDULED)
    notifications.checkAccessExpiry()
    if (outcome is SyncOutcome.Success) scheduler.categoriseNow()
    return Result.success()
  }
}

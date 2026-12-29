package dev.marzahn.money_cat.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

class SyncScheduler(private val context: Context) {
  private val network = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

  fun schedule() {
    val work = WorkManager.getInstance(context)
    work.enqueueUniquePeriodicWork(
      SYNC_WORK,
      ExistingPeriodicWorkPolicy.KEEP,
      PeriodicWorkRequestBuilder<SyncWorker>(8, TimeUnit.HOURS).setConstraints(network).build(),
    )
    work.enqueueUniquePeriodicWork(
      CATEGORISE_WORK,
      ExistingPeriodicWorkPolicy.KEEP,
      PeriodicWorkRequestBuilder<CategoriseWorker>(1, TimeUnit.HOURS).setConstraints(network).build(),
    )
  }

  fun categoriseNow() {
    WorkManager.getInstance(context).enqueueUniqueWork(
      CATEGORISE_NOW,
      ExistingWorkPolicy.REPLACE,
      OneTimeWorkRequestBuilder<CategoriseWorker>().setConstraints(network).build(),
    )
  }

  private companion object {
    const val SYNC_WORK = "sync"
    const val CATEGORISE_WORK = "categorise"
    const val CATEGORISE_NOW = "categorise-now"
  }
}

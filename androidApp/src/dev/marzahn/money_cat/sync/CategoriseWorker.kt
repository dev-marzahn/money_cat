package dev.marzahn.money_cat.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dev.marzahn.money_cat.data.ai.Categoriser
import dev.marzahn.money_cat.data.ai.MatchResolver
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

class CategoriseWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params), KoinComponent {
  private val categoriser: Categoriser by inject()
  private val resolver: MatchResolver by inject()

  override suspend fun doWork(): Result {
    categoriser.categoriseAll()
    resolver.resolve()
    return Result.success()
  }
}

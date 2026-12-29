package dev.marzahn.money_cat

import android.app.Application
import dev.marzahn.money_cat.data.db.MoneyCatDatabase
import dev.marzahn.money_cat.data.di.androidPlatformModule
import dev.marzahn.money_cat.data.di.dataModule
import dev.marzahn.money_cat.di.APP_SCOPE
import dev.marzahn.money_cat.di.appModule
import dev.marzahn.money_cat.notify.Notifications
import dev.marzahn.money_cat.sync.SyncScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.koin.android.ext.android.get
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import org.koin.core.qualifier.named

class MoneyCatApplication : Application() {
  override fun onCreate() {
    super.onCreate()
    startKoin {
      androidContext(this@MoneyCatApplication)
      modules(dataModule, androidPlatformModule(this@MoneyCatApplication), appModule)
    }
    get<Notifications>().createChannel()
    get<CoroutineScope>(named(APP_SCOPE)).launch {
      if (get<MoneyCatDatabase>().accountDao().current() != null) get<SyncScheduler>().schedule()
    }
  }
}

package dev.marzahn.money_cat.notify

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.marzahn.money_cat.MainActivity
import dev.marzahn.money_cat.R
import dev.marzahn.money_cat.data.db.MoneyCatDatabase
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlinx.coroutines.flow.first
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

class Notifications(private val context: Context, private val prefs: DataStore<Preferences>) : KoinComponent {
  private val db: MoneyCatDatabase by inject()
  private val clock: Clock by inject()

  fun createChannel() {
    val channel = NotificationChannel(CHANNEL, "Bank access", NotificationManager.IMPORTANCE_DEFAULT)
    context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
  }

  suspend fun checkAccessExpiry() {
    val account = db.accountDao().current() ?: return
    val left = account.accessExpiresAt - clock.now()
    val threshold = when {
      left <= 1.days -> 1
      left <= 7.days -> 7
      else -> return
    }
    val saved = prefs.data.first()
    if (saved[NOTIFIED_AGREEMENT] == account.agreementId && (saved[NOTIFIED_THRESHOLD] ?: Int.MAX_VALUE) <= threshold) return
    if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
    val open = PendingIntent.getActivity(
      context, 0,
      Intent(context, MainActivity::class.java).putExtra(EXTRA_OPEN_SETTINGS, true),
      PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
    val text = if (threshold == 1) "Lloyds access ends in 1 day" else "Lloyds access ends in 7 days"
    NotificationManagerCompat.from(context).notify(
      ID,
      NotificationCompat.Builder(context, CHANNEL)
        .setSmallIcon(R.drawable.ic_warning)
        .setContentTitle(text)
        .setContentText("Reconnect in Settings to keep the forecast up to date.")
        .setContentIntent(open)
        .setAutoCancel(true)
        .build(),
    )
    prefs.edit {
      it[NOTIFIED_AGREEMENT] = account.agreementId
      it[NOTIFIED_THRESHOLD] = threshold
    }
  }

  companion object {
    const val EXTRA_OPEN_SETTINGS = "open_settings"
    private const val CHANNEL = "bank_access"
    private const val ID = 1
    private val NOTIFIED_AGREEMENT = stringPreferencesKey("expiry_notified_agreement")
    private val NOTIFIED_THRESHOLD = intPreferencesKey("expiry_notified_threshold")
  }
}

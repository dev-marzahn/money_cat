package dev.marzahn.money_cat

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dev.marzahn.money_cat.data.sync.ConnectionService
import dev.marzahn.money_cat.di.APP_SCOPE
import dev.marzahn.money_cat.nav.AppNav
import dev.marzahn.money_cat.ui.theme.MoneyCatTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.koin.android.ext.android.get
import org.koin.core.qualifier.named

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    enableEdgeToEdge()
    super.onCreate(savedInstanceState)
    handleRedirect(intent)
    setContent { MoneyCatTheme { AppNav() } }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    handleRedirect(intent)
  }

  private fun handleRedirect(intent: Intent?) {
    val uri = intent?.data ?: return
    if (uri.scheme != "moneycat" || uri.host != "callback") return
    val ref = uri.getQueryParameter("ref")
    intent.data = null
    get<CoroutineScope>(named(APP_SCOPE)).launch { get<ConnectionService>().complete(ref) }
  }
}

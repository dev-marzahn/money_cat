package dev.marzahn.money_cat.feature.settings

import android.Manifest
import android.content.Context
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.marzahn.money_cat.R
import dev.marzahn.money_cat.data.bank.SANDBOX_INSTITUTION_ID
import dev.marzahn.money_cat.data.secrets.SecretName
import dev.marzahn.money_cat.data.secrets.SecretStatus
import dev.marzahn.money_cat.data.sync.ConnectionState
import dev.marzahn.money_cat.data.sync.LONDON
import dev.marzahn.money_cat.logic.model.Pence
import dev.marzahn.money_cat.ui.components.ActionButton
import dev.marzahn.money_cat.ui.components.ActionKind
import dev.marzahn.money_cat.ui.components.ChoiceChip
import dev.marzahn.money_cat.ui.components.GroupPosition
import dev.marzahn.money_cat.ui.components.IconBadge
import dev.marzahn.money_cat.ui.components.ListRow
import dev.marzahn.money_cat.ui.components.MoneyDialog
import dev.marzahn.money_cat.ui.components.MoneyField
import dev.marzahn.money_cat.ui.components.MoneyTopBar
import dev.marzahn.money_cat.ui.components.NavigationRow
import dev.marzahn.money_cat.ui.components.SectionCard
import dev.marzahn.money_cat.ui.components.SectionHeader
import dev.marzahn.money_cat.ui.components.StatusChip
import dev.marzahn.money_cat.ui.components.TextInput
import dev.marzahn.money_cat.ui.components.Tone
import dev.marzahn.money_cat.ui.components.ValueRow
import dev.marzahn.money_cat.ui.format.editableMoney
import dev.marzahn.money_cat.ui.format.formatDayWithYear
import dev.marzahn.money_cat.ui.format.formatMoney
import dev.marzahn.money_cat.ui.format.parseMoney
import dev.marzahn.money_cat.ui.theme.MoneyCat
import kotlin.time.Clock
import kotlinx.datetime.daysUntil
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.todayIn
import org.koin.compose.viewmodel.koinViewModel

private val KEY_LABELS = mapOf(
  SecretName.GOCARDLESS_SECRET_ID to "GoCardless secret ID",
  SecretName.GOCARDLESS_SECRET_KEY to "GoCardless secret key",
  SecretName.JEV_API_KEY to "Jev API key",
)

private const val EXPIRY_WARNING_DAYS = 7

private fun Context.installedVersion(): String = checkNotNull(packageManager.getPackageInfo(packageName, 0).versionName)

@Composable
fun SettingsScreen(
  onBack: () -> Unit,
  onSyncLog: () -> Unit,
  onCategories: () -> Unit,
  onRules: () -> Unit,
  vm: SettingsViewModel = koinViewModel(),
  connect: ConnectBankViewModel = koinViewModel(),
) {
  val keys by vm.keys.collectAsStateWithLifecycle()
  val account by vm.account.collectAsStateWithLifecycle()
  val connection by connect.state.collectAsStateWithLifecycle()
  val message by vm.message.collectAsStateWithLifecycle()
  val snackbar = remember { SnackbarHostState() }
  val context = LocalContext.current
  val installedVersion = remember(context) { context.installedVersion() }
  val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
  var editing by remember { mutableStateOf<SecretName?>(null) }
  val threshold by vm.lowBalanceThreshold.collectAsStateWithLifecycle()
  var editingThreshold by remember { mutableStateOf(false) }

  LaunchedEffect(Unit) {
    connect.links.collect { link -> CustomTabsIntent.Builder().build().launchUrl(context, link.toUri()) }
  }
  LaunchedEffect(message) {
    message?.let {
      vm.messageShown()
      snackbar.showSnackbar(it)
    }
  }
  LaunchedEffect(connection) {
    val state = connection
    if (state is ConnectionState.ChooseAccount && state.accounts.size == 1) connect.choose(state.accounts.single())
  }

  Scaffold(
    topBar = { MoneyTopBar("Settings", onBack = onBack) },
    snackbarHost = { SnackbarHost(snackbar) },
  ) { padding ->
    LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(bottom = MoneyCat.spacing.xl)) {
      item(key = "bank-title") { SectionHeader("Bank") }
      item(key = "bank") {
        SectionCard {
          val current = account
          Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(R.drawable.ic_bank, tone = if (current == null) Tone.Neutral else Tone.Primary)
            Column(Modifier.weight(1f).padding(start = MoneyCat.spacing.m)) {
              if (current != null) {
                Text(current.displayName, style = MaterialTheme.typography.titleMedium)
                Text("Lloyds · ••••${current.accountNumber?.takeLast(4) ?: "????"}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
              } else {
                Text("Not connected", style = MaterialTheme.typography.titleMedium)
                Text("Connect Lloyds to fetch your balance and transactions.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
            }
          }
          if (current != null) {
            val expiry = current.accessExpiresAt.toLocalDateTime(LONDON).date
            val daysLeft = Clock.System.todayIn(LONDON).daysUntil(expiry)
            StatusChip(
              "Access until ${formatDayWithYear(expiry)} · $daysLeft ${if (daysLeft == 1) "day" else "days"} left",
              tone = if (daysLeft <= EXPIRY_WARNING_DAYS) Tone.Warning else Tone.Income,
              icon = if (daysLeft <= EXPIRY_WARNING_DAYS) R.drawable.ic_warning else R.drawable.ic_check_circle,
            )
          }
          when (val state = connection) {
            is ConnectionState.Failed -> StatusChip("Connection failed: ${state.result}", tone = Tone.Error, icon = R.drawable.ic_error)
            is ConnectionState.AwaitingRedirect -> StatusChip("Waiting for Lloyds…", tone = Tone.Pending, icon = R.drawable.ic_schedule)
            else -> Unit
          }
          ActionButton(
            if (current == null) "Connect Lloyds" else "Reconnect",
            {
              if (Build.VERSION.SDK_INT >= 33) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
              connect.connect()
            },
            kind = if (current == null) ActionKind.Primary else ActionKind.Tonal,
            icon = R.drawable.ic_link,
          )
        }
      }

      item(key = "forecast-title") { SectionHeader("Forecast") }
      item(key = "low-balance") {
        ValueRow(
          "Low-balance warning",
          "Below ${formatMoney(threshold)}",
          { editingThreshold = true },
          supporting = "Days in the next month that end below this are flagged",
        )
      }

      item(key = "data-title") { SectionHeader("Data") }
      item(key = "sync-log") {
        NavigationRow("Sync log", onSyncLog, supporting = "Every bank refresh and its calls", position = GroupPosition(0, 3), leading = { IconBadge(R.drawable.ic_history, tone = Tone.Secondary) })
      }
      item(key = "categories") {
        NavigationRow("Categories", onCategories, supporting = "Add, rename or delete", position = GroupPosition(1, 3), leading = { IconBadge(R.drawable.ic_label, tone = Tone.Secondary) })
      }
      item(key = "rules") {
        NavigationRow("Merchant and category rules", onRules, supporting = "Names and categories you've set", position = GroupPosition(2, 3), leading = { IconBadge(R.drawable.ic_tune, tone = Tone.Secondary) })
      }

      item(key = "keys-title") { SectionHeader("Keys", supporting = "Stored encrypted on this phone; only the last 4 characters are shown") }
      itemsIndexed(keys, key = { _, k -> "key:${k.name}" }) { i, key ->
        val present = key.status == SecretStatus.PRESENT
        ListRow(
          headline = KEY_LABELS.getValue(key.name),
          supporting = if (present) "••••${key.last4.orEmpty()}" else null,
          supportingContent = when (key.status) {
            SecretStatus.PRESENT -> null
            SecretStatus.MISSING -> { { StatusChip("Not set", tone = Tone.Warning) } }
            SecretStatus.UNREADABLE -> { { StatusChip("Couldn't be read: enter it again", tone = Tone.Error) } }
          },
          leading = { IconBadge(R.drawable.ic_key, tone = if (present) Tone.Primary else Tone.Neutral) },
          trailing = {
            Row {
              if (present && key.name != SecretName.GOCARDLESS_SECRET_ID) ActionButton("Test", { vm.test(key.name) }, kind = ActionKind.Text)
              ActionButton(if (present) "Replace" else "Set", { editing = key.name }, kind = ActionKind.Text)
            }
          },
          position = GroupPosition(i, keys.size),
        )
      }

      vm.loadDemoData?.let { loadDemoData ->
        item(key = "dev-title") { SectionHeader("Developer", supporting = "Debug builds only") }
        item(key = "sandbox") {
          ListRow(
            "Connect GoCardless sandbox",
            supporting = "A test bank with made-up data",
            leading = { IconBadge(R.drawable.ic_code, tone = Tone.Pending) },
            position = GroupPosition(0, 2),
            onClick = { connect.connect(SANDBOX_INSTITUTION_ID) },
          )
        }
        item(key = "demo") {
          val enabled = account == null
          ListRow(
            "Load demo data",
            supporting = if (enabled) "14 months of made-up history on every screen" else "Only without a connected account",
            leading = { IconBadge(R.drawable.ic_code, tone = if (enabled) Tone.Pending else Tone.Neutral) },
            position = GroupPosition(1, 2),
            onClick = if (enabled) loadDemoData else null,
          )
        }
      }

      item(key = "about") {
        Column(
          Modifier.fillMaxWidth().padding(top = MoneyCat.spacing.xxl),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(MoneyCat.spacing.xs),
        ) {
          Image(painterResource(R.drawable.ic_logo), contentDescription = null, modifier = Modifier.width(MoneyCat.sizes.avatarLarge * 1.5f))
          Text(
            "Money Cat $installedVersion",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }

  if (editingThreshold) {
    ThresholdDialog(threshold, onDismiss = { editingThreshold = false }) {
      vm.setLowBalanceThreshold(it)
      editingThreshold = false
    }
  }
  editing?.let { name ->
    KeyDialog(KEY_LABELS.getValue(name), onDismiss = { editing = null }) {
      vm.setKey(name, it)
      editing = null
    }
  }
  val state = connection
  if (state is ConnectionState.ChooseAccount && state.accounts.size > 1) {
    AccountPicker(state.accounts, onPick = { connect.choose(it) }, onDismiss = {})
  }
}

@Composable
private fun ThresholdDialog(current: Pence, onDismiss: () -> Unit, onSave: (Pence) -> Unit) {
  var text by remember { mutableStateOf(editableMoney(current)) }
  var overdrawn by remember { mutableStateOf(current.value < 0) }
  val amount = parseMoney(text)
  MoneyDialog(
    "Low-balance warning",
    onDismiss,
    onConfirm = { amount?.let { onSave(Pence(if (overdrawn) -it.value else it.value)) } },
    confirmEnabled = amount != null,
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(MoneyCat.spacing.s)) {
      Text("Flag days whose balance ends below:", style = MaterialTheme.typography.bodyMedium)
      MoneyField(text, { text = it }, "Amount", isError = amount == null)
      Row(horizontalArrangement = Arrangement.spacedBy(MoneyCat.spacing.s)) {
        ChoiceChip("In credit", !overdrawn, { overdrawn = false })
        ChoiceChip("Overdrawn", overdrawn, { overdrawn = true })
      }
    }
  }
}

@Composable
private fun KeyDialog(label: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
  var value by remember { mutableStateOf("") }
  MoneyDialog(label, onDismiss, onConfirm = { onSave(value) }, confirmEnabled = value.isNotBlank()) {
    TextInput(value, { value = it }, "Paste the key", secret = true)
  }
}

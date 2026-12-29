package dev.marzahn.money_cat.nav

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import dev.marzahn.money_cat.R
import dev.marzahn.money_cat.feature.budgets.BudgetsScreen
import dev.marzahn.money_cat.feature.contracts.ContractDetailScreen
import dev.marzahn.money_cat.feature.contracts.ContractsScreen
import dev.marzahn.money_cat.feature.forecast.ForecastScreen
import dev.marzahn.money_cat.feature.settings.CategoriesScreen
import dev.marzahn.money_cat.feature.settings.RulesScreen
import dev.marzahn.money_cat.feature.settings.SettingsScreen
import dev.marzahn.money_cat.feature.settings.SyncLogScreen
import dev.marzahn.money_cat.feature.transactions.TransactionsScreen
import dev.marzahn.money_cat.ui.components.MoneyNavigationBar
import dev.marzahn.money_cat.ui.components.NavItem
import dev.marzahn.money_cat.ui.components.rememberScreenTransitions
import kotlinx.serialization.Serializable

@Serializable data object TabsKey : NavKey

@Serializable data object SettingsKey : NavKey

@Serializable data object SyncLogKey : NavKey

@Serializable data object CategoriesKey : NavKey

@Serializable data object RulesKey : NavKey

@Serializable data class ContractKey(val contractId: Long) : NavKey

private enum class Tab(val item: NavItem) {
  FORECAST(NavItem("Forecast", R.drawable.ic_show_chart)),
  TRANSACTIONS(NavItem("Transactions", R.drawable.ic_list)),
  CONTRACTS(NavItem("Contracts", R.drawable.ic_autorenew)),
  BUDGETS(NavItem("Budgets", R.drawable.ic_pie_chart)),
}

@Composable
fun AppNav() {
  val backStack = rememberNavBackStack(TabsKey)
  fun open(key: NavKey) {
    backStack.add(key)
  }
  fun back() {
    if (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
  }
  val transitions = rememberScreenTransitions()
  NavDisplay(
    backStack = backStack,
    onBack = ::back,
    entryDecorators = listOf(rememberSaveableStateHolderNavEntryDecorator()),
    transitionSpec = { transitions.forward() },
    popTransitionSpec = { transitions.back() },
    predictivePopTransitionSpec = { transitions.predictiveBack() },
    entryProvider = entryProvider {
      entry<TabsKey> {
        Tabs { tab ->
          when (tab) {
            Tab.FORECAST -> ForecastScreen(onOpenSettings = { open(SettingsKey) }, onOpenContract = { open(ContractKey(it)) })
            Tab.TRANSACTIONS -> TransactionsScreen(onOpenContract = { open(ContractKey(it)) })
            Tab.CONTRACTS -> ContractsScreen(onOpen = { open(ContractKey(it)) })
            Tab.BUDGETS -> BudgetsScreen()
          }
        }
      }
      entry<SettingsKey> {
        SettingsScreen(
          onBack = ::back,
          onSyncLog = { open(SyncLogKey) },
          onCategories = { open(CategoriesKey) },
          onRules = { open(RulesKey) },
        )
      }
      entry<SyncLogKey> { SyncLogScreen(onBack = ::back) }
      entry<CategoriesKey> { CategoriesScreen(onBack = ::back) }
      entry<RulesKey> { RulesScreen(onBack = ::back) }
      entry<ContractKey> { key -> ContractDetailScreen(key.contractId, onBack = ::back) }
    },
  )
}

@Composable
private fun Tabs(content: @Composable (Tab) -> Unit) {
  var selected by rememberSaveable { mutableIntStateOf(0) }
  val tabs = rememberSaveableStateHolder()
  val transitions = rememberScreenTransitions()
  Scaffold(
    bottomBar = { MoneyNavigationBar(Tab.entries.map { it.item }, selected = selected) { selected = it } },
  ) { padding ->
    val bottom = PaddingValues(bottom = padding.calculateBottomPadding())
    AnimatedContent(
      targetState = Tab.entries[selected],
      modifier = Modifier.padding(bottom).consumeWindowInsets(bottom),
      transitionSpec = { transitions.fadeThrough() },
      label = "tab",
    ) { tab ->
      tabs.SaveableStateProvider(tab.name) { content(tab) }
    }
  }
}

package dev.marzahn.money_cat.feature.settings

import androidx.compose.foundation.layout.PaddingValues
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
import dev.marzahn.money_cat.ui.components.GroupPosition
import dev.marzahn.money_cat.ui.components.IconAction
import dev.marzahn.money_cat.ui.components.IconBadge
import dev.marzahn.money_cat.ui.components.ListRow
import dev.marzahn.money_cat.ui.components.MoneyTopBar
import dev.marzahn.money_cat.ui.components.SectionHeader
import dev.marzahn.money_cat.ui.components.Tone
import dev.marzahn.money_cat.ui.theme.MoneyCat
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun RulesScreen(onBack: () -> Unit, vm: SettingsViewModel = koinViewModel()) {
  val merchant by vm.merchantRules.collectAsStateWithLifecycle()
  val category by vm.categoryRules.collectAsStateWithLifecycle()
  val categories by vm.categories.collectAsStateWithLifecycle()
  val names = categories.associate { it.id to it.name }
  Scaffold(topBar = { MoneyTopBar("Rules", onBack = onBack) }) { padding ->
    LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(bottom = MoneyCat.spacing.xl)) {
      item { SectionHeader("Names", supporting = "Made when you rename a transaction") }
      if (merchant.isEmpty()) item { ListRow("No name rules yet", supporting = "Rename a transaction to add one", leading = { IconBadge(R.drawable.ic_edit, tone = Tone.Neutral) }) }
      itemsIndexed(merchant, key = { _, r -> "m${r.id}" }) { i, rule ->
        ListRow(
          "“${rule.pattern}”",
          supporting = "Shown as ${rule.displayName}",
          leading = { IconBadge(R.drawable.ic_edit, tone = Tone.Secondary) },
          trailing = { IconAction(R.drawable.ic_delete, "Delete rule", { vm.deleteMerchantRule(rule.id) }) },
          position = GroupPosition(i, merchant.size),
        )
      }
      item { SectionHeader("Categories", supporting = "Made with \"Always use for\" when changing a category") }
      if (category.isEmpty()) item { ListRow("No category rules yet", supporting = "Use \"Always use for\" when changing a category", leading = { IconBadge(R.drawable.ic_label, tone = Tone.Neutral) }) }
      itemsIndexed(category, key = { _, r -> "c${r.id}" }) { i, rule ->
        ListRow(
          "“${rule.pattern}”",
          supporting = "Goes to ${names[rule.categoryId].orEmpty()}",
          leading = { IconBadge(R.drawable.ic_label, tone = Tone.Secondary) },
          trailing = { IconAction(R.drawable.ic_delete, "Delete rule", { vm.deleteCategoryRule(rule.id) }) },
          position = GroupPosition(i, category.size),
        )
      }
    }
  }
}

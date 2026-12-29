package dev.marzahn.money_cat.feature.settings

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.marzahn.money_cat.R
import dev.marzahn.money_cat.data.db.CategoryEntity
import dev.marzahn.money_cat.ui.components.ActionButton
import dev.marzahn.money_cat.ui.components.ActionKind
import dev.marzahn.money_cat.ui.components.GroupPosition
import dev.marzahn.money_cat.ui.components.Monogram
import dev.marzahn.money_cat.ui.components.MainActionButton
import dev.marzahn.money_cat.ui.components.MoneyDialog
import dev.marzahn.money_cat.ui.components.MoneyTopBar
import dev.marzahn.money_cat.ui.components.NavigationRow
import dev.marzahn.money_cat.ui.components.SectionHeader
import dev.marzahn.money_cat.ui.components.TextInput
import dev.marzahn.money_cat.ui.theme.MoneyCat
import org.koin.compose.viewmodel.koinViewModel

private data class CategoryEdit(val category: CategoryEntity?)

@Composable
fun CategoriesScreen(onBack: () -> Unit, vm: SettingsViewModel = koinViewModel()) {
  val categories by vm.categories.collectAsStateWithLifecycle()
  val message by vm.message.collectAsStateWithLifecycle()
  val snackbar = remember { SnackbarHostState() }
  var editing by remember { mutableStateOf<CategoryEdit?>(null) }
  LaunchedEffect(message) {
    message?.let {
      vm.messageShown()
      snackbar.showSnackbar(it)
    }
  }
  Scaffold(
    topBar = { MoneyTopBar("Categories", onBack = onBack) },
    floatingActionButton = { MainActionButton("New category", R.drawable.ic_add, onClick = { editing = CategoryEdit(null) }) },
    snackbarHost = { SnackbarHost(snackbar) },
  ) { padding ->
    LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(bottom = MoneyCat.spacing.fabClearance)) {
      item { SectionHeader("${categories.size} categories", supporting = "Tap one to rename or delete it") }
      itemsIndexed(categories, key = { _, c -> c.id }) { i, category ->
        NavigationRow(
          category.name,
          onClick = { editing = CategoryEdit(category) },
          leading = { Monogram(category.name) },
          position = GroupPosition(i, categories.size),
        )
      }
    }
  }
  editing?.let { edit ->
    var name by remember(edit) { mutableStateOf(edit.category?.name.orEmpty()) }
    MoneyDialog(
      title = if (edit.category == null) "New category" else "Rename category",
      onDismiss = { editing = null },
      onConfirm = {
        if (edit.category == null) vm.addCategory(name) else vm.renameCategory(edit.category.id, name)
        editing = null
      },
      confirmEnabled = name.isNotBlank(),
      extraAction = edit.category?.let { category ->
        {
          ActionButton("Delete", {
            vm.deleteCategory(category.id)
            editing = null
          }, kind = ActionKind.Destructive)
        }
      },
    ) { TextInput(name, { name = it }, "Name") }
  }
}

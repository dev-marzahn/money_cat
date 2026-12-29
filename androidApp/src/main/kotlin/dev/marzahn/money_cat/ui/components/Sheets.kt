package dev.marzahn.money_cat.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.ui.res.painterResource
import dev.marzahn.money_cat.R
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import dev.marzahn.money_cat.ui.theme.MoneyCat

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoneySheet(onDismiss: () -> Unit, scrollable: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
  val state = rememberBottomSheetState(
    initialValue = SheetValue.Hidden,
    enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
  )
  val density = LocalDensity.current
  val window = LocalWindowInfo.current.containerSize.height
  val statusBar = WindowInsets.statusBars.getTop(density)
  val maxHeight = (with(density) { (window - statusBar).toDp() } - SHEET_TOP_CLEARANCE).coerceAtMost(with(density) { window.toDp() } * SHEET_MAX_HEIGHT)
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = state,
    containerColor = CardListColors.page,
    // Material's handle slot wraps the handle in a focusable box that drew a grey square while dragging; the handle is
    // drawn as content instead, and the whole sheet still drags.
    dragHandle = null,
    properties = ModalBottomSheetProperties(isAppearanceLightStatusBars = false, isAppearanceLightNavigationBars = !MoneyCat.colors.isDark),
  ) {
    SheetHandle(Modifier.align(Alignment.CenterHorizontally))
    val scroll = if (scrollable) Modifier.verticalScroll(rememberScrollState()) else Modifier
    Column(
      Modifier.heightIn(max = maxHeight).then(scroll).fillMaxWidth().padding(bottom = MoneyCat.spacing.xl),
      verticalArrangement = Arrangement.spacedBy(MoneyCat.spacing.m),
      content = content,
    )
  }
}

@Composable
fun SheetHeader(
  title: String,
  modifier: Modifier = Modifier,
  supporting: String? = null,
  leading: (@Composable () -> Unit)? = null,
  amount: (@Composable () -> Unit)? = null,
  chips: (@Composable () -> Unit)? = null,
) {
  Column(modifier.fillMaxWidth().padding(horizontal = MoneyCat.spacing.xl), verticalArrangement = Arrangement.spacedBy(MoneyCat.spacing.s)) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      if (leading != null) {
        leading()
        Column(Modifier.padding(start = MoneyCat.spacing.l)) { SheetTitle(title, supporting) }
      } else {
        Column { SheetTitle(title, supporting) }
      }
    }
    amount?.invoke()
    if (chips != null) FlowRow(horizontalArrangement = Arrangement.spacedBy(MoneyCat.spacing.s), verticalArrangement = Arrangement.spacedBy(MoneyCat.spacing.s)) { chips() }
  }
}

@Composable
fun DetailHeader(
  title: String,
  modifier: Modifier = Modifier,
  supporting: String? = null,
  leading: (@Composable () -> Unit)? = null,
  amount: (@Composable () -> Unit)? = null,
  chips: (@Composable () -> Unit)? = null,
) = SheetHeader(title, modifier, supporting, leading, amount, chips)

@Composable
private fun SheetTitle(title: String, supporting: String?) {
  Text(title, style = MaterialTheme.typography.headlineSmall)
  if (supporting != null) Text(supporting, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

data class SheetAction(val label: String, @DrawableRes val icon: Int, val onClick: () -> Unit, val destructive: Boolean = false)

@Composable
fun ActionCard(actions: List<SheetAction>, modifier: Modifier = Modifier) {
  val c = MaterialTheme.colorScheme
  Column(
    modifier.padding(horizontal = MoneyCat.spacing.gutter).fillMaxWidth()
      .clip(MaterialTheme.shapes.extraLarge).background(CardListColors.card),
  ) {
    actions.forEachIndexed { i, action ->
      if (i > 0) {
        HorizontalDivider(
          Modifier.padding(start = MoneyCat.spacing.xl + MoneyCat.sizes.icon + MoneyCat.spacing.l),
          color = c.outlineVariant,
        )
      }
      val color = if (action.destructive) c.error else c.onSurface
      Row(
        Modifier.fillMaxWidth().clickable(onClick = action.onClick).heightIn(min = MoneyCat.sizes.compactRow)
          .padding(horizontal = MoneyCat.spacing.xl),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(
          painterResource(action.icon), contentDescription = null,
          tint = if (action.destructive) c.error else c.primary, modifier = Modifier.size(MoneyCat.sizes.icon),
        )
        Text(
          action.label, style = MaterialTheme.typography.bodyLarge, color = color,
          modifier = Modifier.weight(1f).padding(horizontal = MoneyCat.spacing.l),
        )
        if (!action.destructive) {
          Icon(
            painterResource(R.drawable.ic_chevron_right), contentDescription = null,
            tint = c.onSurfaceVariant, modifier = Modifier.size(MoneyCat.sizes.iconSmall),
          )
        }
      }
    }
  }
}

private const val SHEET_MAX_HEIGHT = 0.88f

private val SHEET_TOP_CLEARANCE = 64.dp + 40.dp

@Composable
private fun SheetHandle(modifier: Modifier = Modifier) {
  Box(
    modifier.padding(vertical = MoneyCat.spacing.l)
      .size(width = 32.dp, height = 4.dp)
      .clip(MoneyCat.shapes.pill)
      .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)),
  )
}

@Composable
fun SheetSection(title: String, modifier: Modifier = Modifier, card: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
  Column(modifier.fillMaxWidth().padding(top = MoneyCat.spacing.s), verticalArrangement = Arrangement.spacedBy(MoneyCat.spacing.s)) {
    Text(
      title,
      style = MaterialTheme.typography.titleSmall,
      color = MaterialTheme.colorScheme.primary,
      modifier = Modifier.padding(horizontal = MoneyCat.spacing.xl),
    )
    if (card) {
      Column(
        Modifier.padding(horizontal = MoneyCat.spacing.gutter).fillMaxWidth()
          .clip(MaterialTheme.shapes.extraLarge).background(CardListColors.card)
          .padding(horizontal = MoneyCat.spacing.l + MoneyCat.spacing.xs, vertical = MoneyCat.spacing.l),
        verticalArrangement = Arrangement.spacedBy(MoneyCat.spacing.m),
        content = content,
      )
    } else {
      content()
    }
  }
}

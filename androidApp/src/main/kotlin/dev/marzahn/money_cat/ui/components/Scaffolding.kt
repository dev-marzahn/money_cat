package dev.marzahn.money_cat.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import android.app.Activity
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.material3.ShortNavigationBarItemDefaults
import androidx.compose.runtime.getValue
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import dev.marzahn.money_cat.R
import dev.marzahn.money_cat.ui.theme.MoneyCat

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun Loading(modifier: Modifier = Modifier) {
  Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
    if (MoneyCat.motion.reduced) LoadingIndicator(progress = { STILL_PROGRESS }) else LoadingIndicator()
  }
}

private const val STILL_PROGRESS = 0.6f

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoneyTopBar(
  title: String,
  onBack: (() -> Unit)? = null,
  onClose: (() -> Unit)? = null,
  hero: Boolean = false,
  actions: @Composable RowScope.() -> Unit = {},
) {
  val root = onBack == null && onClose == null
  val colors = if (hero) {
    TopAppBarDefaults.topAppBarColors(
      containerColor = MoneyCat.colors.heroStart,
      titleContentColor = MoneyCat.colors.onHero,
      actionIconContentColor = MoneyCat.colors.onHero,
      navigationIconContentColor = MoneyCat.colors.onHero,
    )
  } else {
    TopAppBarDefaults.topAppBarColors(containerColor = CardListColors.page)
  }
  if (hero && !MoneyCat.colors.isDark) LightStatusBarIcons()
  TopAppBar(
    title = { Text(title, style = if (root) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleLarge) },
    navigationIcon = {
      when {
        onBack != null -> IconAction(R.drawable.ic_chevron_left, "Back", onBack)
        onClose != null -> IconAction(R.drawable.ic_close, "Close", onClose)
      }
    },
    actions = actions,
    colors = colors,
  )
}

@Composable
private fun LightStatusBarIcons() {
  val view = LocalView.current
  DisposableEffect(view) {
    val window = (view.context as? Activity)?.window
    val controller = window?.let { WindowCompat.getInsetsController(it, view) }
    val before = controller?.isAppearanceLightStatusBars
    controller?.isAppearanceLightStatusBars = false
    onDispose { if (before != null) controller.isAppearanceLightStatusBars = before }
  }
}

data class NavItem(val label: String, @DrawableRes val icon: Int)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MoneyNavigationBar(items: List<NavItem>, selected: Int, onSelect: (Int) -> Unit) {
  val c = MaterialTheme.colorScheme
  val hairline = c.outlineVariant
  val marker = c.primary
  val position by animateFloatAsState(selected.toFloat(), MoneyCat.motion.spatial(), label = "tab marker")
  val colors = ShortNavigationBarItemDefaults.colors(
    selectedIconColor = c.primary,
    selectedTextColorTopIconPosition = c.primary,
    selectedIndicatorColor = Color.Transparent,
    unselectedIconColor = c.onSurfaceVariant,
    unselectedTextColor = c.onSurfaceVariant,
  )
  ShortNavigationBar(
    containerColor = CardListColors.card,
    modifier = Modifier.drawWithContent {
      drawContent()
      val line = TAB_MARKER_HEIGHT.toPx()
      drawRect(hairline, size = Size(size.width, HAIRLINE.toPx()))
      val slot = size.width / items.size
      val width = slot * TAB_MARKER_WIDTH
      drawRoundRect(
        marker,
        topLeft = Offset(slot * position + (slot - width) / 2, 0f),
        size = Size(width, line),
        cornerRadius = CornerRadius(line, line),
      )
    },
  ) {
    items.forEachIndexed { index, item ->
      ShortNavigationBarItem(
        selected = index == selected,
        onClick = { onSelect(index) },
        icon = { Icon(painterResource(item.icon), contentDescription = null) },
        label = { Text(item.label) },
        colors = colors,
      )
    }
  }
}

private val HAIRLINE = 1.dp
private val TAB_MARKER_HEIGHT = 3.dp

private const val TAB_MARKER_WIDTH = 0.56f

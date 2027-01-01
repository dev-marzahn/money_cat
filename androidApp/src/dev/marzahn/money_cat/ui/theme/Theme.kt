package dev.marzahn.money_cat.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MoneyCatTheme(isDark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
  CompositionLocalProvider(
    LocalMoneyCatColors provides if (isDark) MoneyCatColors.Dark else MoneyCatColors.Light,
    LocalAmountTypography provides AmountTypography(),
    LocalMoneyCatShapes provides MoneyCatShapes(),
    LocalSpacing provides Spacing(),
    LocalSizes provides Sizes(),
    LocalMoneyCatMotion provides rememberMoneyCatMotion(),
  ) {
    MaterialExpressiveTheme(
      colorScheme = remember(isDark) { moneyCatColorScheme(isDark).let { if (isDark) it else it.copy(background = it.surfaceContainerLow) } },
      motionScheme = MotionScheme.expressive(),
      shapes = MoneyCatMaterialShapes,
      typography = remember { moneyCatTypography() },
      content = content,
    )
  }
}

object MoneyCat {
  val colors: MoneyCatColors
    @Composable @ReadOnlyComposable get() = LocalMoneyCatColors.current
  val amounts: AmountTypography
    @Composable @ReadOnlyComposable get() = LocalAmountTypography.current
  val shapes: MoneyCatShapes
    @Composable @ReadOnlyComposable get() = LocalMoneyCatShapes.current
  val spacing: Spacing
    @Composable @ReadOnlyComposable get() = LocalSpacing.current
  val sizes: Sizes
    @Composable @ReadOnlyComposable get() = LocalSizes.current
  val motion: MoneyCatMotion
    @Composable @ReadOnlyComposable get() = LocalMoneyCatMotion.current
}

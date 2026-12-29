package dev.marzahn.money_cat.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
data class Spacing(
  val none: Dp = 0.dp,
  val xxs: Dp = 2.dp,
  val xs: Dp = 4.dp,
  val s: Dp = 8.dp,
  val m: Dp = 12.dp,
  val l: Dp = 16.dp,
  val xl: Dp = 24.dp,
  val xxl: Dp = 32.dp,
  val xxxl: Dp = 48.dp,
  val gutter: Dp = 12.dp,
  val groupGap: Dp = 2.dp,
  val fabClearance: Dp = 88.dp,
)

@Immutable
data class Sizes(
  val avatar: Dp = 36.dp,
  val avatarLarge: Dp = 56.dp,
  val icon: Dp = 24.dp,
  val iconSmall: Dp = 18.dp,
  val iconTiny: Dp = 14.dp,
  val illustration: Dp = 160.dp,
  val compactRow: Dp = 56.dp,
  val valueWidth: Dp = 176.dp,
  val chartHeight: Dp = 72.dp,
  val stuckHeaderElevation: Dp = 3.dp,
  val heroChipBorder: Dp = 1.5.dp,
)

internal val LocalSpacing = staticCompositionLocalOf { Spacing() }
internal val LocalSizes = staticCompositionLocalOf { Sizes() }

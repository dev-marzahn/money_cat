package dev.marzahn.money_cat.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

internal val MoneyCatMaterialShapes = Shapes(
  extraSmall = RoundedCornerShape(4.dp),
  small = RoundedCornerShape(8.dp),
  medium = RoundedCornerShape(12.dp),
  large = RoundedCornerShape(20.dp),
  extraLarge = RoundedCornerShape(28.dp),
)

@Immutable
data class MoneyCatShapes(
  val hero: Shape = RoundedCornerShape(32.dp),
  val card: Shape = RoundedCornerShape(24.dp),
  val banner: Shape = RoundedCornerShape(20.dp),
  val pill: Shape = CircleShape,
  val avatar: Shape = CircleShape,
)

internal val LocalMoneyCatShapes = staticCompositionLocalOf { MoneyCatShapes() }

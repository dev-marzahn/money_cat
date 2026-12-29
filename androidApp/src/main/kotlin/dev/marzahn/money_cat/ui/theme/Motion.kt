package dev.marzahn.money_cat.ui.theme

import android.provider.Settings
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
data class MoneyCatMotion(
  val reduced: Boolean = false,
  val slideDistance: Dp = 30.dp,
  val sharedAxisMillis: Int = 450,
  val fadeThroughMillis: Int = 300,
  val fadeThroughScale: Float = 0.92f,
) {
  @Composable
  @ReadOnlyComposable
  fun <T> spatial(): FiniteAnimationSpec<T> = MaterialTheme.motionScheme.defaultSpatialSpec()

  @Composable
  @ReadOnlyComposable
  fun <T> fastSpatial(): FiniteAnimationSpec<T> = MaterialTheme.motionScheme.fastSpatialSpec()

  @Composable
  @ReadOnlyComposable
  fun <T> effects(): FiniteAnimationSpec<T> = MaterialTheme.motionScheme.defaultEffectsSpec()

  @Composable
  @ReadOnlyComposable
  fun <T> fastEffects(): FiniteAnimationSpec<T> = MaterialTheme.motionScheme.fastEffectsSpec()

  @Composable
  @ReadOnlyComposable
  fun <T> slowEffects(): FiniteAnimationSpec<T> = MaterialTheme.motionScheme.slowEffectsSpec()
}

@Composable
internal fun rememberMoneyCatMotion(): MoneyCatMotion {
  val resolver = LocalContext.current.contentResolver
  return remember(resolver) {
    val scale = Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    MoneyCatMotion(reduced = scale == 0f)
  }
}

internal val LocalMoneyCatMotion = staticCompositionLocalOf { MoneyCatMotion() }

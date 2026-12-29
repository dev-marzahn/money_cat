package dev.marzahn.money_cat.ui.components

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import dev.marzahn.money_cat.ui.theme.MoneyCat

@Stable
class ScreenTransitions internal constructor(
  private val slide: FiniteAnimationSpec<IntOffset>,
  private val scale: FiniteAnimationSpec<Float>,
  private val distance: Int,
  private val axisMillis: Int,
  private val fadeThroughMillis: Int,
  private val fadeThroughScale: Float,
) {
  fun forward(): ContentTransform =
    (slideInHorizontally(slide) { distance } + fadeIn(enterSpec(axisMillis))) togetherWith
      (slideOutHorizontally(slide) { -distance } + fadeOut(exitSpec(axisMillis)))

  fun back(): ContentTransform =
    (slideInHorizontally(slide) { -distance } + fadeIn(enterSpec(axisMillis))) togetherWith
      (slideOutHorizontally(slide) { distance } + fadeOut(exitSpec(axisMillis)))

  fun predictiveBack(): ContentTransform =
    fadeIn(enterSpec(axisMillis)) togetherWith (scaleOut(scale, targetScale = PREDICTIVE_BACK_SCALE) + fadeOut(exitSpec(axisMillis)))

  fun fadeThrough(): ContentTransform =
    (fadeIn(enterSpec(fadeThroughMillis)) + scaleIn(enterSpec(fadeThroughMillis), initialScale = fadeThroughScale)) togetherWith
      fadeOut(exitSpec(fadeThroughMillis))

  private fun exitSpec(total: Int) = tween<Float>((total * FADE_THROUGH_THRESHOLD).toInt(), easing = FastOutLinearInEasing)

  private fun enterSpec(total: Int): FiniteAnimationSpec<Float> {
    val delay = (total * FADE_THROUGH_THRESHOLD).toInt()
    return tween(total - delay, delayMillis = delay, easing = LinearOutSlowInEasing)
  }

  private companion object {
    const val FADE_THROUGH_THRESHOLD = 0.35f
    const val PREDICTIVE_BACK_SCALE = 0.9f
  }
}

@Composable
fun rememberScreenTransitions(): ScreenTransitions {
  val motion = MoneyCat.motion
  val distance = with(LocalDensity.current) { motion.slideDistance.roundToPx() }
  val slide = motion.spatial<IntOffset>()
  val scale = motion.spatial<Float>()
  return remember(distance, slide, scale) {
    ScreenTransitions(slide, scale, distance, motion.sharedAxisMillis, motion.fadeThroughMillis, motion.fadeThroughScale)
  }
}

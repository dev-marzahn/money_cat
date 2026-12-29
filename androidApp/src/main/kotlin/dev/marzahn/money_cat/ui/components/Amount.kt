package dev.marzahn.money_cat.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.material3.LocalContentColor
import androidx.compose.ui.unit.IntOffset
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import dev.marzahn.money_cat.logic.model.Pence
import dev.marzahn.money_cat.ui.format.formatMoney
import dev.marzahn.money_cat.ui.format.formatSignedMoney
import dev.marzahn.money_cat.ui.theme.MoneyCat

enum class AmountTone {
  Auto,

  Neutral,

  Muted,

  Income,

  Warning,

  Negative,
}

@Composable
fun amountColor(pence: Pence, tone: AmountTone, signed: Boolean = true): Color = when (tone) {
  AmountTone.Auto -> if (signed && pence.value > 0) MoneyCat.colors.income else MaterialTheme.colorScheme.onSurface
  AmountTone.Neutral -> LocalContentColor.current
  AmountTone.Muted -> MaterialTheme.colorScheme.onSurfaceVariant
  AmountTone.Income -> MoneyCat.colors.income
  AmountTone.Warning -> MoneyCat.colors.warning
  AmountTone.Negative -> MaterialTheme.colorScheme.error
}

@Composable
fun Amount(
  pence: Pence,
  modifier: Modifier = Modifier,
  style: TextStyle = MoneyCat.amounts.row,
  tone: AmountTone = AmountTone.Auto,
  signed: Boolean = true,
) {
  Text(
    if (signed) formatSignedMoney(pence) else formatMoney(pence),
    modifier = modifier,
    style = style,
    color = amountColor(pence, tone, signed),
    maxLines = 1,
  )
}

@Composable
fun Balance(pence: Pence, modifier: Modifier = Modifier, style: TextStyle = MoneyCat.amounts.small) {
  Amount(pence, modifier, style, tone = if (pence.value < 0) AmountTone.Negative else AmountTone.Neutral, signed = false)
}

@Composable
fun HeroAmount(pence: Pence, modifier: Modifier = Modifier, color: Color = LocalContentColor.current) {
  val style = MoneyCat.amounts.hero
  val penceScale = MoneyCat.amounts.heroPenceScale
  val error = MaterialTheme.colorScheme.error
  val slide = MoneyCat.motion.spatial<IntOffset>()
  val fadeIn = MoneyCat.motion.effects<Float>()
  val fadeOut = MoneyCat.motion.fastEffects<Float>()
  AnimatedContent(
    targetState = pence,
    modifier = modifier,
    transitionSpec = {
      val up = targetState.value > initialState.value
      (slideInVertically(slide) { if (up) it / 2 else -it / 2 } + fadeIn(fadeIn)) togetherWith
        (slideOutVertically(slide) { if (up) -it / 2 else it / 2 } + fadeOut(fadeOut))
    },
    label = "hero amount",
  ) { value ->
    val text = formatMoney(value)
    val dot = text.lastIndexOf('.')
    Text(
      buildAnnotatedString {
        append(text.substring(0, dot))
        withStyle(SpanStyle(fontSize = style.fontSize * penceScale)) { append(text.substring(dot)) }
      },
      style = style,
      color = if (value.value < 0) error else color,
      maxLines = 1,
    )
  }
}

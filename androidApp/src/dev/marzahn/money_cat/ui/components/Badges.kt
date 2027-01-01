package dev.marzahn.money_cat.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import dev.marzahn.money_cat.R
import dev.marzahn.money_cat.ui.theme.MoneyCat

enum class Tone { Neutral, Primary, Secondary, Pending, Income, Warning, Error }

@Composable
fun Tone.colors(): Pair<Color, Color> {
  val c = MaterialTheme.colorScheme
  val m = MoneyCat.colors
  return when (this) {
    Tone.Neutral, Tone.Pending -> c.surfaceContainerHighest to c.onSurfaceVariant
    Tone.Primary -> c.primaryContainer to c.onPrimaryContainer
    Tone.Secondary -> c.secondaryContainer to c.onSecondaryContainer
    Tone.Income -> m.incomeContainer to m.onIncomeContainer
    Tone.Warning -> m.warningContainer to m.onWarningContainer
    Tone.Error -> c.errorContainer to c.onErrorContainer
  }
}

internal val LocalOnHero = staticCompositionLocalOf { false }

@Composable
private fun Tone.heroColor(): Color {
  val m = MoneyCat.colors
  return when (this) {
    Tone.Neutral, Tone.Pending, Tone.Secondary -> m.onHeroVariant
    Tone.Primary -> m.onHero
    Tone.Income -> m.onHeroIncome
    Tone.Warning -> m.onHeroWarning
    Tone.Error -> m.onHeroNegative
  }
}

@Composable
fun Monogram(name: String, modifier: Modifier = Modifier, tone: Tone = Tone.Secondary, size: Dp = MoneyCat.sizes.avatar) {
  val (container, content) = tone.colors()
  val letter = name.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "£"
  Box(modifier.size(size).background(container, MoneyCat.shapes.avatar), contentAlignment = Alignment.Center) {
    Text(
      letter,
      color = content,
      style = if (size > MoneyCat.sizes.avatar) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium,
    )
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun IconBadge(@DrawableRes icon: Int, modifier: Modifier = Modifier, tone: Tone = Tone.Primary, size: Dp = MoneyCat.sizes.avatar) {
  val (container, content) = tone.colors()
  Box(modifier.size(size).background(container, MaterialShapes.Cookie9Sided.toShape()), contentAlignment = Alignment.Center) {
    Icon(painterResource(icon), contentDescription = null, tint = content, modifier = Modifier.size(MoneyCat.sizes.iconSmall + (size - MoneyCat.sizes.avatar) / 2))
  }
}

@Composable
fun SelectedBadge(modifier: Modifier = Modifier) {
  Box(modifier.size(MoneyCat.sizes.avatar).background(MaterialTheme.colorScheme.primary, MoneyCat.shapes.avatar), contentAlignment = Alignment.Center) {
    Icon(painterResource(R.drawable.ic_check), contentDescription = "Selected", tint = MaterialTheme.colorScheme.onPrimary)
  }
}

@Composable
fun StatusChip(
  text: String,
  modifier: Modifier = Modifier,
  tone: Tone = Tone.Neutral,
  @DrawableRes icon: Int? = null,
  prominent: Boolean = false,
) {
  val onHero = LocalOnHero.current
  val (container, content) = if (onHero) Color.Transparent to tone.heroColor() else tone.colors()
  Surface(
    color = container,
    contentColor = content,
    shape = MoneyCat.shapes.pill,
    border = if (onHero) BorderStroke(MoneyCat.sizes.heroChipBorder, content) else null,
    modifier = modifier,
  ) {
    Row(
      Modifier.padding(
        horizontal = if (prominent) MoneyCat.spacing.m else MoneyCat.spacing.s,
        vertical = if (prominent) MoneyCat.spacing.xs + MoneyCat.spacing.xxs else MoneyCat.spacing.xxs,
      ),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      if (icon != null) {
        Icon(
          painterResource(icon),
          contentDescription = null,
          modifier = Modifier
            .padding(end = if (prominent) MoneyCat.spacing.s else MoneyCat.spacing.xs)
            .size(if (prominent) MoneyCat.sizes.iconSmall else MoneyCat.sizes.iconTiny),
        )
      }
      Text(text, style = if (prominent) MaterialTheme.typography.labelLarge else MaterialTheme.typography.labelMedium, maxLines = 2)
    }
  }
}

@Composable
fun ChoiceChip(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
  FilterChip(
    selected = selected,
    onClick = onClick,
    label = { Text(label) },
    modifier = modifier,
    leadingIcon = if (selected) {
      { Icon(painterResource(R.drawable.ic_check), contentDescription = null, modifier = Modifier.size(MoneyCat.sizes.iconSmall)) }
    } else {
      null
    },
  )
}

package dev.marzahn.money_cat.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import dev.marzahn.money_cat.ui.theme.LocalMoneyCatColors
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import dev.marzahn.money_cat.R
import dev.marzahn.money_cat.logic.model.Pence
import dev.marzahn.money_cat.ui.theme.MoneyCat

enum class CardTone {
  Default,

  List,
}

@Composable
fun SectionCard(
  modifier: Modifier = Modifier,
  title: String? = null,
  tone: CardTone = CardTone.Default,
  onClick: (() -> Unit)? = null,
  content: @Composable ColumnScope.() -> Unit,
) {
  val (container, onContainer) = when (tone) {
    CardTone.Default -> CardListColors.card to MaterialTheme.colorScheme.onSurface
    CardTone.List -> CardListColors.card to MaterialTheme.colorScheme.onSurface
  }
  val shape = if (tone == CardTone.List) MaterialTheme.shapes.extraLarge else MoneyCat.shapes.card
  val placed = modifier.fillMaxWidth().padding(horizontal = MoneyCat.spacing.gutter, vertical = MoneyCat.spacing.xs)
  val body: @Composable () -> Unit = {
    Column(Modifier.padding(MoneyCat.spacing.l), verticalArrangement = Arrangement.spacedBy(MoneyCat.spacing.m)) {
      if (title != null) Text(title, style = MaterialTheme.typography.titleMedium)
      content()
    }
  }
  if (onClick != null) {
    Surface(onClick = onClick, color = container, contentColor = onContainer, shape = shape, modifier = placed, content = body)
  } else {
    Surface(color = container, contentColor = onContainer, shape = shape, modifier = placed, content = body)
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HeroBand(modifier: Modifier = Modifier, overlap: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
  val colors = MoneyCat.colors
  val depth = MaterialTheme.shapes.extraLarge.topStart
  Box(
    modifier
      .fillMaxWidth()
      .drawBehind {
        if (overlap) drawRect(colors.heroEnd, topLeft = Offset(0f, size.height), size = Size(size.width, depth.toPx(size, this)))
      }
      .background(Brush.verticalGradient(listOf(colors.heroStart, colors.heroEnd))),
  ) {
    Image(
      painterResource(R.drawable.ic_cat_silhouette),
      contentDescription = null,
      colorFilter = ColorFilter.tint(colors.onHero.copy(alpha = 0.1f)),
      modifier = Modifier.align(Alignment.BottomEnd).width(MoneyCat.sizes.illustration * 1.2f)
        .padding(end = MoneyCat.spacing.l, bottom = MoneyCat.spacing.s),
    )
    MaterialExpressiveTheme(
      colorScheme = MaterialTheme.colorScheme.copy(error = colors.onHeroNegative),
      motionScheme = MaterialTheme.motionScheme,
      shapes = MaterialTheme.shapes,
      typography = MaterialTheme.typography,
    ) {
      CompositionLocalProvider(
        LocalContentColor provides colors.onHero,
        LocalMoneyCatColors provides colors.copy(warning = colors.onHeroWarning),
        LocalOnHero provides true,
      ) {
        Column(
          Modifier.padding(horizontal = MoneyCat.spacing.xl).padding(top = MoneyCat.spacing.s, bottom = MoneyCat.spacing.m),
          verticalArrangement = Arrangement.spacedBy(MoneyCat.spacing.xs),
          content = content,
        )
      }
    }
  }
}

@Composable
fun Eyebrow(text: String, modifier: Modifier = Modifier) {
  Text(text, modifier = modifier, style = MaterialTheme.typography.labelLarge, color = LocalContentColor.current.copy(alpha = 0.78f))
}

data class Stat(val label: String, val amount: Pence, val tone: AmountTone = AmountTone.Neutral, val note: String? = null)

@Composable
fun SummaryCard(stats: List<Stat>, modifier: Modifier = Modifier, tone: CardTone = CardTone.Default) {
  SectionCard(modifier, tone = tone) {
    Row(horizontalArrangement = Arrangement.spacedBy(MoneyCat.spacing.l)) {
      stats.forEach { stat ->
        Column(Modifier.weight(1f)) {
          Eyebrow(stat.label)
          Amount(stat.amount, style = MoneyCat.amounts.medium, tone = stat.tone, signed = false)
          if (stat.note != null) {
            Text(stat.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
        }
      }
    }
  }
}

enum class BannerTone { Info, Warning, Error }

@Composable
fun Banner(
  text: String,
  modifier: Modifier = Modifier,
  tone: BannerTone = BannerTone.Info,
  @DrawableRes icon: Int = when (tone) {
    BannerTone.Info -> R.drawable.ic_info
    BannerTone.Warning -> R.drawable.ic_warning
    BannerTone.Error -> R.drawable.ic_error
  },
  title: String? = null,
  actionLabel: String? = null,
  onAction: () -> Unit = {},
) {
  val (container, content) = when (tone) {
    BannerTone.Info -> Tone.Secondary.colors()
    BannerTone.Warning -> Tone.Warning.colors()
    BannerTone.Error -> Tone.Error.colors()
  }
  Surface(
    color = container,
    contentColor = content,
    shape = MoneyCat.shapes.banner,
    modifier = modifier.fillMaxWidth().padding(horizontal = MoneyCat.spacing.gutter, vertical = MoneyCat.spacing.xs),
  ) {
    Row(
      Modifier.padding(start = MoneyCat.spacing.l, end = MoneyCat.spacing.s, top = MoneyCat.spacing.m, bottom = MoneyCat.spacing.m),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(painterResource(icon), contentDescription = null)
      Column(Modifier.weight(1f).padding(horizontal = MoneyCat.spacing.m)) {
        if (title != null) Text(title, style = MaterialTheme.typography.titleSmall)
        Text(text, style = MaterialTheme.typography.bodyMedium)
      }
      if (actionLabel != null) ActionButton(actionLabel, onAction, kind = ActionKind.Text)
    }
  }
}

@Composable
fun EmptyState(
  title: String,
  body: String,
  modifier: Modifier = Modifier,
  actionLabel: String? = null,
  onAction: () -> Unit = {},
) {
  Column(
    modifier.fillMaxWidth().padding(horizontal = MoneyCat.spacing.xxl, vertical = MoneyCat.spacing.xxl),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(MoneyCat.spacing.s),
  ) {
    Image(
      painterResource(R.drawable.ic_logo),
      contentDescription = null,
      modifier = Modifier.width(MoneyCat.sizes.illustration).padding(bottom = MoneyCat.spacing.m),
    )
    Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
    Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    if (actionLabel != null) {
      ActionButton(actionLabel, onAction, kind = ActionKind.Tonal, modifier = Modifier.padding(top = MoneyCat.spacing.s).wrapContentSize())
    }
  }
}

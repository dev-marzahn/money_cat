package dev.marzahn.money_cat.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import dev.marzahn.money_cat.R
import dev.marzahn.money_cat.logic.model.Pence
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material3.Surface
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import dev.marzahn.money_cat.ui.theme.MoneyCat

@Composable
fun DayHeader(
  title: String,
  modifier: Modifier = Modifier,
  hint: String? = null,
  balance: Pence? = null,
  balanceLabel: String? = null,
  highlight: Boolean = false,
  low: Boolean = false,
  tag: (@Composable () -> Unit)? = null,
  figure: (@Composable () -> Unit)? = null,
  dense: Boolean = false,
  stuck: () -> Float = { 0f },
) {
  val top = if (dense) MoneyCat.spacing.s else MoneyCat.spacing.m
  val bottom = if (dense) MoneyCat.spacing.xs else MoneyCat.spacing.s
  val pill = MaterialTheme.colorScheme.secondaryContainer
  val elevation = MoneyCat.sizes.stuckHeaderElevation
  val placed = modifier.fillMaxWidth()
    .padding(horizontal = MoneyCat.spacing.gutter)
    .padding(top = top - MoneyCat.spacing.xs, bottom = bottom - MoneyCat.spacing.xs)
  val small = dense
  Box(placed) {
    Box(
      Modifier.matchParentSize().graphicsLayer {
        val t = stuck()
        alpha = t
        shadowElevation = elevation.toPx() * t * t * t
        shape = CircleShape
        clip = true
      }.background(pill),
    )
    DayHeaderContent(
      Modifier.fillMaxWidth().padding(horizontal = MoneyCat.spacing.xs + MoneyCat.spacing.m, vertical = MoneyCat.spacing.xs * 1.5f),
      title, hint, balance, balanceLabel, highlight, low, tag, figure, small,
    )
  }
}

@Composable
fun rememberStuckProgress(listState: LazyListState, index: Int): State<Float> = remember(listState, index) {
  derivedStateOf {
    if (listState.firstVisibleItemIndex >= index) return@derivedStateOf 1f
    val info = listState.layoutInfo
    val item = info.visibleItemsInfo.firstOrNull { it.index == index } ?: return@derivedStateOf 0f
    if (item.size == 0) return@derivedStateOf 0f
    (1f - (item.offset - info.viewportStartOffset).toFloat() / item.size).coerceIn(0f, 1f)
  }
}

@Composable
private fun DayHeaderContent(
  modifier: Modifier,
  title: String,
  hint: String?,
  balance: Pence?,
  balanceLabel: String?,
  highlight: Boolean,
  low: Boolean,
  tag: (@Composable () -> Unit)?,
  figure: (@Composable () -> Unit)?,
  small: Boolean,
) {
  Row(modifier, verticalAlignment = Alignment.Bottom) {
    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MoneyCat.spacing.s)) {
      Text(
        title,
        style = if (small) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
        color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
      )
      if (hint != null) {
        Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
      tag?.invoke()
    }
    figure?.invoke()
    if (balance != null) {
      Column(horizontalAlignment = Alignment.End) {
        if (balanceLabel != null) {
          Text(balanceLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (low) LowBalance(balance) else Balance(balance)
      }
    }
  }
}

@Composable
private fun LowBalance(balance: Pence) {
  val (container, content) = Tone.Warning.colors()
  Surface(
    color = container,
    contentColor = content,
    shape = MoneyCat.shapes.pill,
    modifier = Modifier.semantics(mergeDescendants = true) { stateDescription = "Low balance" },
  ) {
    Row(
      Modifier.padding(start = MoneyCat.spacing.xs + MoneyCat.spacing.xxs, end = MoneyCat.spacing.s),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(MoneyCat.spacing.xs),
    ) {
      Icon(painterResource(R.drawable.ic_trending_down), contentDescription = null, modifier = Modifier.size(MoneyCat.sizes.iconTiny))
      Amount(balance, style = MoneyCat.amounts.small, tone = AmountTone.Neutral, signed = false)
    }
  }
}

@Composable
fun PeriodDivider(
  title: String,
  modifier: Modifier = Modifier,
  closingLabel: String? = null,
  closingBalance: Pence? = null,
  rule: Boolean = true,
) {
  Column(
    modifier.fillMaxWidth().background(CardListColors.page).padding(horizontal = MoneyCat.spacing.gutter)
      .padding(top = MoneyCat.spacing.xxl, bottom = if (rule) MoneyCat.spacing.xs else MoneyCat.spacing.m),
    verticalArrangement = Arrangement.spacedBy(MoneyCat.spacing.s),
  ) {
    if (rule) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Row(Modifier.padding(horizontal = MoneyCat.spacing.xs), verticalAlignment = Alignment.CenterVertically) {
      Text(title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
      if (closingLabel != null && closingBalance != null) {
        Column(horizontalAlignment = Alignment.End) {
          Text(closingLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          Balance(closingBalance, style = MoneyCat.amounts.row)
        }
      }
    }
  }
}

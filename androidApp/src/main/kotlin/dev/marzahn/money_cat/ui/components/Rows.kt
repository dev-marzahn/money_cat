package dev.marzahn.money_cat.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import dev.marzahn.money_cat.R
import dev.marzahn.money_cat.ui.theme.MoneyCat

@Immutable
data class GroupPosition(val index: Int, val count: Int) {
  val isLast: Boolean get() = index == count - 1

  companion object {
    val Single = GroupPosition(0, 1)
  }
}

@Immutable
data class CardSlice(val first: Boolean, val last: Boolean)

object CardListColors {
  val page: Color
    @Composable @ReadOnlyComposable get() = if (MoneyCat.colors.isDark) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceContainerLow

  val card: Color
    @Composable @ReadOnlyComposable get() =
      if (MoneyCat.colors.isDark) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.surfaceContainerLowest
}

@Composable
internal fun cardSlice(slice: CardSlice): Modifier {
  val corner = MaterialTheme.shapes.extraLarge.topStart
  val square = CornerSize(0)
  val top = if (slice.first) corner else square
  val bottom = if (slice.last) corner else square
  return Modifier
    .padding(horizontal = MoneyCat.spacing.gutter)
    .clip(RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom))
    .background(CardListColors.card)
    .padding(top = if (slice.first) MoneyCat.spacing.xs else MoneyCat.spacing.none, bottom = if (slice.last) MoneyCat.spacing.s else MoneyCat.spacing.none)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun singleRowShapes(): ListItemShapes {
  val first = ListItemDefaults.segmentedShapes(index = 0, count = 2)
  val top = first.shape as? CornerBasedShape ?: return first
  return ListItemDefaults.shapes(shape = top.copy(bottomStart = top.topStart, bottomEnd = top.topEnd))
}

enum class RowEmphasis {
  Normal,

  Warning,
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun rowColors(emphasis: RowEmphasis): ListItemColors {
  val c = MaterialTheme.colorScheme
  val (container, content) = when (emphasis) {
    RowEmphasis.Normal -> CardListColors.card to c.onSurface
    RowEmphasis.Warning -> MoneyCat.colors.warningContainer to MoneyCat.colors.onWarningContainer
  }
  return ListItemDefaults.segmentedColors(
    containerColor = container,
    contentColor = content,
    leadingContentColor = content,
    trailingContentColor = content,
    supportingContentColor = if (emphasis == RowEmphasis.Normal) c.onSurfaceVariant else content,
    overlineContentColor = if (emphasis == RowEmphasis.Normal) c.primary else content,
    selectedContainerColor = c.secondaryContainer,
    selectedContentColor = c.onSecondaryContainer,
    selectedLeadingContentColor = c.onSecondaryContainer,
    selectedTrailingContentColor = c.onSecondaryContainer,
    selectedSupportingContentColor = c.onSecondaryContainer,
  )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ListRow(
  headline: String,
  modifier: Modifier = Modifier,
  position: GroupPosition = GroupPosition.Single,
  overline: String? = null,
  supporting: String? = null,
  supportingContent: (@Composable () -> Unit)? = null,
  leading: (@Composable () -> Unit)? = null,
  trailing: (@Composable () -> Unit)? = null,
  emphasis: RowEmphasis = RowEmphasis.Normal,
  selected: Boolean = false,
  onClick: (() -> Unit)? = null,
  onLongClick: (() -> Unit)? = null,
) {
  val outer = modifier
    .padding(horizontal = MoneyCat.spacing.gutter)
    .padding(bottom = if (position.isLast) MoneyCat.spacing.none else MoneyCat.spacing.groupGap)
  val shapes = if (position.count == 1) singleRowShapes() else ListItemDefaults.segmentedShapes(index = position.index, count = position.count)
  val colors = rowColors(emphasis)
  val headlineContent: @Composable () -> Unit = {
    Text(headline, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge)
  }
  val supportingSlot: (@Composable () -> Unit)? = when {
    supportingContent != null || supporting != null -> {
      {
        Column(verticalArrangement = Arrangement.spacedBy(MoneyCat.spacing.xs)) {
          if (supporting != null) Text(supporting, maxLines = 2, overflow = TextOverflow.Ellipsis)
          supportingContent?.invoke()
        }
      }
    }
    else -> null
  }
  val overlineSlot: (@Composable () -> Unit)? = overline?.let { { Text(it, maxLines = 1) } }
  if (onClick != null || onLongClick != null) {
    SegmentedListItem(
      selected = selected,
      onClick = onClick ?: {},
      shapes = shapes,
      modifier = outer.heightIn(min = MoneyCat.sizes.compactRow),
      leadingContent = leading,
      trailingContent = trailing,
      overlineContent = overlineSlot,
      supportingContent = supportingSlot,
      onLongClick = onLongClick,
      colors = colors,
      content = headlineContent,
    )
  } else {
    ListItem(
      headlineContent = headlineContent,
      modifier = outer.clip(shapes.shape),
      overlineContent = overlineSlot,
      supportingContent = supportingSlot,
      leadingContent = leading,
      trailingContent = trailing,
      colors = ListItemDefaults.colors(
        containerColor = colors.containerColor,
        headlineColor = colors.contentColor,
        leadingIconColor = colors.leadingContentColor,
        trailingIconColor = colors.trailingContentColor,
        supportingColor = colors.supportingContentColor,
        overlineColor = colors.overlineContentColor,
      ),
    )
  }
}

@Composable
private fun groupShape(position: GroupPosition, selected: Boolean): Shape {
  val outer = MaterialTheme.shapes.large
  val inner = MaterialTheme.shapes.extraSmall
  val top = if (selected || position.index == 0) outer.topStart else inner.topStart
  val bottom = if (selected || position.isLast) outer.bottomStart else inner.bottomStart
  return RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CompactRow(
  headline: String,
  modifier: Modifier = Modifier,
  position: GroupPosition = GroupPosition.Single,
  slice: CardSlice? = null,
  supporting: String? = null,
  tags: (@Composable RowScope.() -> Unit)? = null,
  leading: (@Composable () -> Unit)? = null,
  trailing: (@Composable () -> Unit)? = null,
  emphasis: RowEmphasis = RowEmphasis.Normal,
  selected: Boolean = false,
  onClick: (() -> Unit)? = null,
  onLongClick: (() -> Unit)? = null,
) {
  val c = MaterialTheme.colorScheme
  val (container, content, secondary) = when {
    selected -> Triple(c.secondaryContainer, c.onSecondaryContainer, c.onSecondaryContainer)
    emphasis == RowEmphasis.Warning -> Triple(MoneyCat.colors.warningContainer, MoneyCat.colors.onWarningContainer, MoneyCat.colors.onWarningContainer)
    else -> Triple(CardListColors.card, c.onSurface, c.onSurfaceVariant)
  }
  val clickable = if (onClick != null || onLongClick != null) {
    Modifier.combinedClickable(onClick = onClick ?: {}, onLongClick = onLongClick)
  } else {
    Modifier
  }
  val placed = if (slice != null) {
    val tile = if (container == CardListColors.card) Modifier else Modifier.background(container)
    modifier
      .then(cardSlice(slice))
      .padding(horizontal = MoneyCat.spacing.xs)
      .fillMaxWidth()
      .clip(MaterialTheme.shapes.large)
      .then(tile)
  } else {
    modifier
      .padding(horizontal = MoneyCat.spacing.gutter)
      .padding(bottom = if (position.isLast) MoneyCat.spacing.none else MoneyCat.spacing.groupGap)
      .fillMaxWidth()
      .clip(groupShape(position, selected))
      .background(container)
  }
  Row(
    placed
      .then(clickable)
      .heightIn(min = MoneyCat.sizes.compactRow)
      .padding(horizontal = MoneyCat.spacing.m, vertical = MoneyCat.spacing.s),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    CompositionLocalProvider(LocalContentColor provides content) {
      if (leading != null) {
        leading()
        Spacer(Modifier.width(MoneyCat.spacing.m))
      }
      Column(Modifier.weight(1f)) {
        Text(headline, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge)
        if (tags != null || supporting != null) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MoneyCat.spacing.xs)) {
            tags?.invoke(this)
            if (supporting != null) {
              Text(supporting, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium, color = secondary)
            }
          }
        }
      }
      if (trailing != null) {
        Spacer(Modifier.width(MoneyCat.spacing.m))
        trailing()
      }
    }
  }
}

@Composable
fun TagIcon(@DrawableRes icon: Int, description: String, tone: Tone = Tone.Primary) {
  val color = when (tone) {
    Tone.Warning -> MoneyCat.colors.warning
    Tone.Error -> MaterialTheme.colorScheme.error
    Tone.Income -> MoneyCat.colors.income
    Tone.Neutral, Tone.Pending -> MaterialTheme.colorScheme.onSurfaceVariant
    Tone.Primary, Tone.Secondary -> MaterialTheme.colorScheme.primary
  }
  Icon(painterResource(icon), contentDescription = description, tint = color, modifier = Modifier.size(MoneyCat.sizes.iconTiny))
}

@Composable
fun NavigationRow(
  headline: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  position: GroupPosition = GroupPosition.Single,
  supporting: String? = null,
  leading: (@Composable () -> Unit)? = null,
) {
  ListRow(
    headline = headline,
    modifier = modifier,
    position = position,
    supporting = supporting,
    leading = leading,
    trailing = { Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null) },
    onClick = onClick,
  )
}

@Composable
fun ValueRow(
  label: String,
  value: String,
  onEdit: () -> Unit,
  modifier: Modifier = Modifier,
  position: GroupPosition = GroupPosition.Single,
  supporting: String? = null,
) {
  CompactRow(
    headline = label,
    supporting = supporting,
    modifier = modifier.semantics(mergeDescendants = true) { contentDescription = "$label: $value. Edit" },
    position = position,
    trailing = {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MoneyCat.spacing.s)) {
        Text(
          value,
          style = MaterialTheme.typography.bodyLarge,
          color = MaterialTheme.colorScheme.primary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          textAlign = TextAlign.End,
          modifier = Modifier.widthIn(max = MoneyCat.sizes.valueWidth),
        )
        Icon(painterResource(R.drawable.ic_edit), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(MoneyCat.sizes.iconSmall))
      }
    },
    onClick = onEdit,
  )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SwitchRow(
  headline: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
  position: GroupPosition = GroupPosition.Single,
  supporting: String? = null,
  leading: (@Composable () -> Unit)? = null,
) {
  SegmentedListItem(
    checked = checked,
    onCheckedChange = onCheckedChange,
    shapes = ListItemDefaults.segmentedShapes(index = position.index, count = position.count),
    modifier = modifier
      .padding(horizontal = MoneyCat.spacing.gutter)
      .padding(bottom = if (position.isLast) MoneyCat.spacing.none else MoneyCat.spacing.groupGap)
      .heightIn(min = MoneyCat.sizes.compactRow),
    leadingContent = leading,
    trailingContent = { Switch(checked = checked, onCheckedChange = null) },
    supportingContent = supporting?.let { { Text(it) } },
    colors = rowColors(RowEmphasis.Normal),
  ) { Text(headline, style = MaterialTheme.typography.bodyLarge) }
}

@Composable
fun SectionHeader(
  title: String,
  modifier: Modifier = Modifier,
  supporting: String? = null,
  trailing: (@Composable () -> Unit)? = null,
) {
  Row(
    modifier
      .fillMaxWidth()
      .padding(start = MoneyCat.spacing.gutter + MoneyCat.spacing.xs, end = MoneyCat.spacing.gutter + MoneyCat.spacing.xs)
      .padding(top = MoneyCat.spacing.xl, bottom = MoneyCat.spacing.s),
    verticalAlignment = Alignment.Bottom,
  ) {
    Column(Modifier.weight(1f)) {
      Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
      if (supporting != null) {
        Text(supporting, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
    }
    trailing?.invoke()
  }
}

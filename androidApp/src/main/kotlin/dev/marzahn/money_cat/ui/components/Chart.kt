package dev.marzahn.money_cat.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.marzahn.money_cat.logic.model.Pence
import dev.marzahn.money_cat.ui.theme.MoneyCat

@Composable
fun BalanceChart(
  balances: List<Pence>,
  threshold: Pence,
  startLabel: String,
  endLabel: String,
  description: String,
  modifier: Modifier = Modifier,
) {
  if (balances.size < 2) return
  val line = LocalContentColor.current
  val warning = MoneyCat.colors.warning
  val motion = MoneyCat.motion
  val reveal = remember { Animatable(if (motion.reduced) 1f else 0f) }
  val revealSpec = motion.slowEffects<Float>()
  LaunchedEffect(Unit) { reveal.animateTo(1f, revealSpec) }
  val lowestIndex = remember(balances) { balances.indices.minBy { balances[it].value } }
  Column(modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = description }) {
    Spacer(
      Modifier
        .fillMaxWidth()
        .height(MoneyCat.sizes.chartHeight)
        .drawWithCache {
          val lo = minOf(balances.minOf { it.value }, threshold.value)
          val hi = maxOf(balances.maxOf { it.value }, threshold.value).let { if (it == lo) lo + 1 else it }
          val inset = 4.dp.toPx()
          val h = size.height - 2 * inset
          fun y(pence: Long) = inset + h * (1f - (pence - lo).toFloat() / (hi - lo).toFloat())
          val step = size.width / balances.size
          val path = Path().apply {
            moveTo(0f, y(balances[0].value))
            balances.forEachIndexed { i, b ->
              lineTo(i * step, y(b.value))
              lineTo((i + 1) * step, y(b.value))
            }
          }
          val area = Path().apply {
            addPath(path)
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
          }
          val fill = Brush.verticalGradient(listOf(line.copy(alpha = 0.20f), line.copy(alpha = 0.02f)))
          val stroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
          val thresholdY = y(threshold.value)
          val dash = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()))
          val lowest = Offset((lowestIndex + 0.5f) * step, y(balances[lowestIndex].value))
          val lowColor = if (balances[lowestIndex].value < threshold.value) warning else line
          onDrawBehind {
            drawLine(warning.copy(alpha = 0.7f), Offset(0f, thresholdY), Offset(size.width, thresholdY), 1.dp.toPx(), pathEffect = dash)
            clipRect(right = size.width * reveal.value) {
              drawPath(area, fill)
              drawPath(path, line, style = stroke)
            }
            if (reveal.value >= (lowestIndex + 0.5f) / balances.size) {
              drawCircle(line, radius = 5.dp.toPx(), center = lowest)
              drawCircle(lowColor, radius = 3.5.dp.toPx(), center = lowest)
            }
          }
        },
    )
    Row(Modifier.fillMaxWidth().padding(top = MoneyCat.spacing.xs), horizontalArrangement = Arrangement.SpaceBetween) {
      Text(startLabel, style = MaterialTheme.typography.labelSmall, color = line.copy(alpha = 0.78f))
      Text(endLabel, style = MaterialTheme.typography.labelSmall, color = line.copy(alpha = 0.78f))
    }
  }
}

data class PaymentBar(val amount: Pence, val label: String)

@Composable
fun PaymentBars(paid: List<PaymentBar>, next: PaymentBar?, modifier: Modifier = Modifier, description: String) {
  val all = paid + listOfNotNull(next)
  val max = all.maxOfOrNull { kotlin.math.abs(it.amount.value) }?.takeIf { it > 0 } ?: 1L
  val fill = MaterialTheme.colorScheme.secondaryContainer
  val dash = MaterialTheme.colorScheme.primary
  val shape = MaterialTheme.shapes.small
  Column(modifier.fillMaxWidth().semantics { contentDescription = description }) {
    Row(Modifier.fillMaxWidth().height(MoneyCat.sizes.chartHeight), horizontalArrangement = Arrangement.spacedBy(MoneyCat.spacing.s)) {
      all.forEachIndexed { i, bar ->
        val share = (kotlin.math.abs(bar.amount.value).toFloat() / max).coerceIn(MIN_BAR_SHARE, 1f)
        val isNext = next != null && i == all.lastIndex
        Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.BottomCenter) {
          val bar = Modifier.fillMaxWidth().fillMaxHeight(share)
          if (isNext) {
            Box(
              bar.drawWithCache {
                val stroke = Stroke(width = 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())))
                val outline = shape.createOutline(size, layoutDirection, this)
                onDrawBehind { drawOutline(outline, dash, style = stroke) }
              },
            )
          } else {
            Box(bar.clip(shape).background(fill))
          }
        }
      }
    }
    Row(Modifier.fillMaxWidth().padding(top = MoneyCat.spacing.xs), horizontalArrangement = Arrangement.spacedBy(MoneyCat.spacing.s)) {
      all.forEachIndexed { i, bar ->
        val isNext = next != null && i == all.lastIndex
        Text(
          bar.label,
          style = MaterialTheme.typography.labelSmall,
          color = if (isNext) dash else MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
          modifier = Modifier.weight(1f),
        )
      }
    }
  }
}

private const val MIN_BAR_SHARE = 0.08f

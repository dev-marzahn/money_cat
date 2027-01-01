package dev.marzahn.money_cat.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import dev.marzahn.money_cat.logic.model.Pence
import dev.marzahn.money_cat.ui.theme.MoneyCat

data class BudgetPace(val spent: Float, val month: Float) {
  val over: Boolean get() = spent > 1f
  val ahead: Boolean get() = !over && spent > month + 0.05f
}

fun budgetPace(spent: Pence, total: Pence, dayOfMonth: Int, daysInMonth: Int): BudgetPace = BudgetPace(
  spent = if (total.value <= 0L) 1f else spent.value.toFloat() / total.value,
  month = dayOfMonth.toFloat() / daysInMonth,
)

@Composable
fun BudgetMeter(pace: BudgetPace, modifier: Modifier = Modifier) {
  val color = when {
    pace.over -> MaterialTheme.colorScheme.error
    pace.ahead -> MoneyCat.colors.warning
    else -> MaterialTheme.colorScheme.primary
  }
  val target = pace.spent.coerceIn(0f, 1f)
  val reduced = MoneyCat.motion.reduced
  val progress = remember { Animatable(if (reduced) target else 0f) }
  val spec = MoneyCat.motion.spatial<Float>()
  LaunchedEffect(target) { progress.animateTo(target, spec) }
  val tick = MaterialTheme.colorScheme.onSurfaceVariant
  LinearWavyProgressIndicator(
    progress = { progress.value },
    modifier = modifier.fillMaxWidth().drawWithContent {
      drawContent()
      val x = size.width * pace.month.coerceIn(0f, 1f)
      drawLine(tick, Offset(x, -3.dp.toPx()), Offset(x, size.height + 3.dp.toPx()), 2.dp.toPx(), cap = StrokeCap.Round)
    },
    color = color,
    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
  )
}

package dev.marzahn.money_cat.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import dev.marzahn.money_cat.ui.theme.MoneyCat

enum class ActionKind { Primary, Tonal, Outlined, Text, Destructive }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ActionButton(
  label: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  kind: ActionKind = ActionKind.Primary,
  @DrawableRes icon: Int? = null,
  enabled: Boolean = true,
) {
  val content: @Composable RowScope.() -> Unit = {
    if (icon != null) {
      Icon(painterResource(icon), contentDescription = null, modifier = Modifier.padding(end = MoneyCat.spacing.s).size(MoneyCat.sizes.iconSmall))
    }
    Text(label)
  }
  val shapes = ButtonDefaults.shapes()
  when (kind) {
    ActionKind.Primary -> Button(onClick, shapes, modifier, enabled, content = content)
    ActionKind.Tonal -> FilledTonalButton(onClick, shapes, modifier, enabled, content = content)
    ActionKind.Outlined -> OutlinedButton(onClick, shapes, modifier, enabled, content = content)
    ActionKind.Text -> TextButton(onClick, shapes, modifier, enabled, content = content)
    ActionKind.Destructive -> TextButton(
      onClick, shapes, modifier, enabled,
      colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
      content = content,
    )
  }
}

@Composable
fun ActionRow(modifier: Modifier = Modifier, content: @Composable FlowRowScope.() -> Unit) {
  FlowRow(
    modifier = modifier,
    horizontalArrangement = Arrangement.spacedBy(MoneyCat.spacing.s),
    verticalArrangement = Arrangement.spacedBy(MoneyCat.spacing.s),
    content = content,
  )
}

@Composable
fun ButtonStack(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
  Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(MoneyCat.spacing.s), content = content)
}

@Composable
fun IconAction(@DrawableRes icon: Int, description: String, onClick: () -> Unit, modifier: Modifier = Modifier, tint: Color = Color.Unspecified) {
  IconButton(onClick = onClick, modifier = modifier) {
    if (tint == Color.Unspecified) {
      Icon(painterResource(icon), contentDescription = description)
    } else {
      Icon(painterResource(icon), contentDescription = description, tint = tint)
    }
  }
}

@Composable
fun MainActionButton(label: String, @DrawableRes icon: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
  ExtendedFloatingActionButton(
    onClick = onClick,
    modifier = modifier,
    icon = { Icon(painterResource(icon), contentDescription = null) },
    text = { Text(label) },
  )
}

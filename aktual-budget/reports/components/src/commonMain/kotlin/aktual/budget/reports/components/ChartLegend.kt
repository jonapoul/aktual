package aktual.budget.reports.components

import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.Dimens
import aktual.core.ui.HorizontalSpacer
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Composable
internal fun LegendItem(text: String, color: Color, modifier: Modifier = Modifier) =
  Row(modifier = modifier, verticalAlignment = CenterVertically) {
    LegendDot(color)
    HorizontalSpacer(LegendDotGap)
    Text(text = text, style = typography.bodySmall)
  }

@Composable
internal fun LegendDot(color: Color, modifier: Modifier = Modifier) =
  Box(modifier = modifier.size(LegendDotSize).background(color, CircleShape))

internal val LegendDotGap = Dimens.Medium
private val LegendDotSize = 12.dp

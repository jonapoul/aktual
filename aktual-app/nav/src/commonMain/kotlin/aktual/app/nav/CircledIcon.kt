package aktual.app.nav

import aktual.core.ui.AktualTheme.colors
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
internal fun CircledIcon(
  icon: ImageVector,
  modifier: Modifier = Modifier,
  size: Dp = 88.dp,
  iconSize: Dp = 40.dp,
) {
  Box(
    modifier =
      modifier
        .size(size)
        .background(colors.cardBackground, CircleShape)
        .border(1.dp, colors.cardShadow, CircleShape),
    contentAlignment = Center,
  ) {
    Icon(
      modifier = Modifier.size(iconSize),
      imageVector = icon,
      contentDescription = null,
      tint = colors.accentText,
    )
  }
}

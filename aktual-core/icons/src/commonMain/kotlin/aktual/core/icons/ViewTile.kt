@file:Suppress("BooleanLiteralArgument", "UnusedReceiverParameter")

package aktual.core.icons

import aktual.core.icons.internal.aktualIcon
import aktual.core.icons.internal.aktualPath
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder

val AktualIcons.ViewTile: ImageVector by lazy {
  aktualIcon(name = "ViewTile", size = 20f, padded = true) {
    aktualPath {
      square(x = 0f, y = 0f)
      square(x = 0f, y = 11f)
      square(x = 11f, y = 0f)
      square(x = 11f, y = 11f)
    }
  }
}

// A 9x9 outlined square with a 2 unit border, as upstream draws each tile
private fun PathBuilder.square(x: Float, y: Float) {
  moveTo(x, y)
  horizontalLineToRelative(9f)
  verticalLineToRelative(9f)
  horizontalLineTo(x)
  verticalLineTo(y)
  close()
  moveTo(x + 2f, y + 2f)
  verticalLineToRelative(5f)
  horizontalLineToRelative(5f)
  verticalLineTo(y + 2f)
  horizontalLineTo(x + 2f)
  close()
}

@file:Suppress("BooleanLiteralArgument", "UnusedReceiverParameter")

package aktual.core.icons

import aktual.core.icons.internal.aktualIcon
import aktual.core.icons.internal.aktualPath
import androidx.compose.ui.graphics.vector.ImageVector

val AktualIcons.ViewTile: ImageVector by lazy {
  aktualIcon(name = "ViewTile", size = 20f, padded = true) {
    aktualPath {
      moveTo(0f, 0f)
      horizontalLineToRelative(9f)
      verticalLineToRelative(9f)
      horizontalLineTo(0f)
      verticalLineTo(0f)
      close()
      moveToRelative(2f, 2f)
      verticalLineToRelative(5f)
      horizontalLineToRelative(5f)
      verticalLineTo(2f)
      horizontalLineTo(2f)
      close()
      moveToRelative(-2f, 9f)
      horizontalLineToRelative(9f)
      verticalLineToRelative(9f)
      horizontalLineTo(0f)
      verticalLineToRelative(-9f)
      close()
      moveToRelative(2f, 2f)
      verticalLineToRelative(5f)
      horizontalLineToRelative(5f)
      verticalLineToRelative(-5f)
      horizontalLineTo(2f)
      close()
      moveToRelative(9f, -13f)
      horizontalLineToRelative(9f)
      verticalLineToRelative(9f)
      horizontalLineToRelative(-9f)
      verticalLineTo(0f)
      close()
      moveToRelative(2f, 2f)
      verticalLineToRelative(5f)
      horizontalLineToRelative(5f)
      verticalLineTo(2f)
      horizontalLineToRelative(-5f)
      close()
      moveToRelative(-2f, 9f)
      horizontalLineToRelative(9f)
      verticalLineToRelative(9f)
      horizontalLineToRelative(-9f)
      verticalLineToRelative(-9f)
      close()
      moveToRelative(2f, 2f)
      verticalLineToRelative(5f)
      horizontalLineToRelative(5f)
      verticalLineToRelative(-5f)
      horizontalLineToRelative(-5f)
      close()
    }
  }
}

@file:Suppress("BooleanLiteralArgument", "UnusedReceiverParameter")

package aktual.core.icons

import aktual.core.icons.internal.aktualIcon
import aktual.core.icons.internal.aktualPath
import androidx.compose.ui.graphics.vector.ImageVector

val AktualIcons.ViewList: ImageVector by lazy {
  aktualIcon(name = "ViewList", size = 20f, padded = true) {
    aktualPath {
      moveTo(0f, 3f)
      horizontalLineToRelative(20f)
      verticalLineToRelative(2f)
      horizontalLineTo(0f)
      verticalLineTo(3f)
      close()
      moveToRelative(0f, 4f)
      horizontalLineToRelative(20f)
      verticalLineToRelative(2f)
      horizontalLineTo(0f)
      verticalLineTo(7f)
      close()
      moveToRelative(0f, 4f)
      horizontalLineToRelative(20f)
      verticalLineToRelative(2f)
      horizontalLineTo(0f)
      verticalLineToRelative(-2f)
      close()
      moveToRelative(0f, 4f)
      horizontalLineToRelative(20f)
      verticalLineToRelative(2f)
      horizontalLineTo(0f)
      verticalLineToRelative(-2f)
      close()
    }
  }
}

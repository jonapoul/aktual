@file:Suppress("BooleanLiteralArgument", "UnusedReceiverParameter")

package aktual.core.icons

import aktual.core.icons.internal.aktualIcon
import aktual.core.icons.internal.aktualPath
import androidx.compose.ui.graphics.vector.ImageVector

val AktualIcons.User: ImageVector by lazy {
  aktualIcon(name = "User", size = 20f, padded = true) {
    aktualPath {
      moveTo(5f, 5f)
      arcToRelative(5f, 5f, 0f, false, true, 10f, 0f)
      verticalLineToRelative(2f)
      arcTo(5f, 5f, 0f, false, true, 5f, 7f)
      verticalLineTo(5f)
      close()
      moveTo(0f, 16.68f)
      arcTo(19.9f, 19.9f, 0f, false, true, 10f, 14f)
      curveToRelative(3.64f, 0f, 7.06f, 0.97f, 10f, 2.68f)
      verticalLineTo(20f)
      horizontalLineTo(0f)
      verticalLineToRelative(-3.32f)
      close()
    }
  }
}

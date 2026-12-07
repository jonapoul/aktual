@file:Suppress("BooleanLiteralArgument", "UnusedReceiverParameter")

package aktual.core.icons

import aktual.core.icons.internal.aktualIcon
import aktual.core.icons.internal.aktualPath
import androidx.compose.ui.graphics.vector.ImageVector

val AktualIcons.CloudUpload: ImageVector by lazy {
  aktualIcon(name = "CloudUpload", size = 20f, padded = true) {
    aktualPath {
      moveTo(16.88f, 9.1f)
      arcTo(4f, 4f, 0f, false, true, 16f, 17f)
      horizontalLineTo(5f)
      arcToRelative(5f, 5f, 0f, false, true, -1f, -9.9f)
      verticalLineTo(7f)
      arcToRelative(3f, 3f, 0f, false, true, 4.52f, -2.59f)
      arcTo(4.98f, 4.98f, 0f, false, true, 17f, 8f)
      curveToRelative(0f, 0.38f, -0.04f, 0.74f, -0.12f, 1.1f)
      close()
      moveTo(11f, 11f)
      horizontalLineToRelative(3f)
      lineToRelative(-4f, -4f)
      lineToRelative(-4f, 4f)
      horizontalLineToRelative(3f)
      verticalLineToRelative(3f)
      horizontalLineToRelative(2f)
      verticalLineToRelative(-3f)
      close()
    }
  }
}

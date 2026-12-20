@file:Suppress("BooleanLiteralArgument", "UnusedReceiverParameter")

package aktual.core.icons

import aktual.core.icons.internal.aktualIcon
import aktual.core.icons.internal.aktualPath
import androidx.compose.ui.graphics.vector.ImageVector

val AktualIcons.Bug: ImageVector by lazy {
  aktualIcon(name = "Bug", size = 20f, padded = true) {
    aktualPath {
      moveTo(15.3f, 14.89f)
      lineToRelative(2.77f, 2.77f)
      arcToRelative(1f, 1f, 0f, false, true, 0f, 1.41f)
      arcToRelative(1f, 1f, 0f, false, true, -1.41f, 0f)
      lineToRelative(-2.59f, -2.58f)
      arcTo(5.99f, 5.99f, 0f, false, true, 11f, 18f)
      verticalLineTo(9.04f)
      arcToRelative(1f, 1f, 0f, false, false, -2f, 0f)
      verticalLineTo(18f)
      arcToRelative(5.98f, 5.98f, 0f, false, true, -3.07f, -1.51f)
      lineToRelative(-2.59f, 2.58f)
      arcToRelative(1f, 1f, 0f, false, true, -1.41f, 0f)
      arcToRelative(1f, 1f, 0f, false, true, 0f, -1.41f)
      lineToRelative(2.77f, -2.77f)
      arcTo(5.95f, 5.95f, 0f, false, true, 4.07f, 13f)
      horizontalLineTo(1f)
      arcToRelative(1f, 1f, 0f, true, true, 0f, -2f)
      horizontalLineToRelative(3f)
      verticalLineTo(8.41f)
      lineTo(0.93f, 5.34f)
      arcToRelative(1f, 1f, 0f, false, true, 0f, -1.41f)
      arcToRelative(1f, 1f, 0f, false, true, 1.41f, 0f)
      lineToRelative(2.1f, 2.1f)
      horizontalLineToRelative(11.12f)
      lineToRelative(2.1f, -2.1f)
      arcToRelative(1f, 1f, 0f, false, true, 1.41f, 0f)
      arcToRelative(1f, 1f, 0f, false, true, 0f, 1.41f)
      lineTo(16f, 8.41f)
      verticalLineTo(11f)
      horizontalLineToRelative(3f)
      arcToRelative(1f, 1f, 0f, true, true, 0f, 2f)
      horizontalLineToRelative(-3.07f)
      curveToRelative(-0.1f, 0.67f, -0.32f, 1.31f, -0.63f, 1.89f)
      close()
      moveTo(15f, 5f)
      horizontalLineTo(5f)
      arcToRelative(5f, 5f, 0f, true, true, 10f, 0f)
      close()
    }
  }
}

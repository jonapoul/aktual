@file:Suppress("BooleanLiteralArgument", "UnusedReceiverParameter")

package aktual.core.icons

import aktual.core.icons.internal.aktualIcon
import aktual.core.icons.internal.aktualPath
import androidx.compose.ui.graphics.vector.ImageVector

val AktualIcons.StoreFront: ImageVector by lazy {
  aktualIcon(name = "StoreFront", size = 20f, padded = true) {
    aktualPath {
      moveTo(18f, 9.87f)
      verticalLineTo(20f)
      horizontalLineTo(2f)
      verticalLineTo(9.87f)
      arcToRelative(4.25f, 4.25f, 0f, false, false, 3f, -0.38f)
      verticalLineTo(14f)
      horizontalLineToRelative(10f)
      verticalLineTo(9.5f)
      arcToRelative(4.26f, 4.26f, 0f, false, false, 3f, 0.37f)
      close()
      moveTo(3f, 0f)
      horizontalLineToRelative(4f)
      lineToRelative(-0.67f, 6.03f)
      arcTo(3.43f, 3.43f, 0f, false, true, 3f, 9f)
      curveTo(1.34f, 9f, 0.42f, 7.73f, 0.95f, 6.15f)
      lineTo(3f, 0f)
      close()
      moveToRelative(5f, 0f)
      horizontalLineToRelative(4f)
      lineToRelative(0.7f, 6.3f)
      curveToRelative(0.17f, 1.5f, -0.91f, 2.7f, -2.42f, 2.7f)
      horizontalLineToRelative(-0.56f)
      arcTo(2.38f, 2.38f, 0f, false, true, 7.3f, 6.3f)
      lineTo(8f, 0f)
      close()
      moveToRelative(5f, 0f)
      horizontalLineToRelative(4f)
      lineToRelative(2.05f, 6.15f)
      curveTo(19.58f, 7.73f, 18.65f, 9f, 17f, 9f)
      arcToRelative(3.42f, 3.42f, 0f, false, true, -3.33f, -2.97f)
      lineTo(13f, 0f)
      close()
    }
  }
}

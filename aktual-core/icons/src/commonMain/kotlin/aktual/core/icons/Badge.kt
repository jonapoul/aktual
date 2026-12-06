@file:Suppress("BooleanLiteralArgument", "UnusedReceiverParameter")

package aktual.core.icons

import aktual.core.icons.internal.aktualIcon
import aktual.core.icons.internal.aktualPath
import androidx.compose.ui.graphics.vector.ImageVector

val AktualIcons.Badge: ImageVector by lazy {
  aktualIcon(name = "Badge", size = 20f, padded = true) {
    aktualPath {
      moveTo(10f, 12f)
      arcToRelative(6f, 6f, 0f, true, true, 0f, -12f)
      arcToRelative(6f, 6f, 0f, false, true, 0f, 12f)
      close()
      moveToRelative(0f, -3f)
      arcToRelative(3f, 3f, 0f, true, false, 0f, -6f)
      arcToRelative(3f, 3f, 0f, false, false, 0f, 6f)
      close()
      moveToRelative(4f, 2.75f)
      verticalLineTo(20f)
      lineToRelative(-4f, -4f)
      lineToRelative(-4f, 4f)
      verticalLineToRelative(-8.25f)
      arcToRelative(6.97f, 6.97f, 0f, false, false, 8f, 0f)
      close()
    }
  }
}

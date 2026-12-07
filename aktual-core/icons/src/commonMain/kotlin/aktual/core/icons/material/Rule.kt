@file:Suppress("UnusedReceiverParameter")

package aktual.core.icons.material

import aktual.core.icons.material.internal.materialIcon
import aktual.core.icons.material.internal.materialPath
import androidx.compose.ui.graphics.vector.ImageVector

val MaterialIcons.Rule: ImageVector by lazy {
  materialIcon(name = "Rule", viewportSize = 960f) {
    materialPath {
      moveTo(576f, 800f)
      lineToRelative(-56f, -56f)
      lineToRelative(104f, -104f)
      lineToRelative(-104f, -104f)
      lineToRelative(56f, -56f)
      lineToRelative(104f, 104f)
      lineToRelative(104f, -104f)
      lineToRelative(56f, 56f)
      lineToRelative(-104f, 104f)
      lineToRelative(104f, 104f)
      lineToRelative(-56f, 56f)
      lineToRelative(-104f, -104f)
      lineToRelative(-104f, 104f)
      close()
      moveToRelative(79f, -360f)
      lineTo(513f, 298f)
      lineToRelative(56f, -56f)
      lineToRelative(85f, 85f)
      lineToRelative(170f, -170f)
      lineToRelative(56f, 57f)
      lineToRelative(-225f, 226f)
      close()
      moveTo(80f, 680f)
      verticalLineToRelative(-80f)
      horizontalLineToRelative(360f)
      verticalLineToRelative(80f)
      horizontalLineTo(80f)
      close()
      moveToRelative(0f, -320f)
      verticalLineToRelative(-80f)
      horizontalLineToRelative(360f)
      verticalLineToRelative(80f)
      horizontalLineTo(80f)
      close()
    }
  }
}

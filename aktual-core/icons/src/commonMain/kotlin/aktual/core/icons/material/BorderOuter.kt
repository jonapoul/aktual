@file:Suppress("UnusedReceiverParameter")

package aktual.core.icons.material

import aktual.core.icons.material.internal.materialIcon
import aktual.core.icons.material.internal.materialPath
import androidx.compose.ui.graphics.vector.ImageVector

val MaterialIcons.BorderOuter: ImageVector by lazy {
  materialIcon(name = "BorderOuter", viewportSize = 960f) {
    materialPath {
      moveTo(200f, 760f)
      horizontalLineToRelative(560f)
      verticalLineToRelative(-560f)
      horizontalLineTo(200f)
      verticalLineToRelative(560f)
      close()
      moveToRelative(-80f, 80f)
      verticalLineToRelative(-720f)
      horizontalLineToRelative(720f)
      verticalLineToRelative(720f)
      horizontalLineTo(120f)
      close()
      moveToRelative(160f, -320f)
      verticalLineToRelative(-80f)
      horizontalLineToRelative(80f)
      verticalLineToRelative(80f)
      horizontalLineToRelative(-80f)
      close()
      moveToRelative(160f, 160f)
      verticalLineToRelative(-80f)
      horizontalLineToRelative(80f)
      verticalLineToRelative(80f)
      horizontalLineToRelative(-80f)
      close()
      moveToRelative(0f, -160f)
      verticalLineToRelative(-80f)
      horizontalLineToRelative(80f)
      verticalLineToRelative(80f)
      horizontalLineToRelative(-80f)
      close()
      moveToRelative(0f, -160f)
      verticalLineToRelative(-80f)
      horizontalLineToRelative(80f)
      verticalLineToRelative(80f)
      horizontalLineToRelative(-80f)
      close()
      moveToRelative(160f, 160f)
      verticalLineToRelative(-80f)
      horizontalLineToRelative(80f)
      verticalLineToRelative(80f)
      horizontalLineToRelative(-80f)
      close()
    }
  }
}

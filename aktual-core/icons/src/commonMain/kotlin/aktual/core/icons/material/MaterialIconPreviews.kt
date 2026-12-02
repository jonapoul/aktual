package aktual.core.icons.material

import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.datasource.CollectionPreviewParameterProvider

@Preview
@Composable
private fun PreviewMaterial(@PreviewParameter(MaterialIconsProvider::class) icon: ImageVector) =
  MaterialTheme {
    Icon(imageVector = icon, contentDescription = null, tint = White)
  }

private class MaterialIconsProvider :
  CollectionPreviewParameterProvider<ImageVector>(materialIcons) {
  override fun getDisplayName(index: Int) = materialIcons[index].name.removePrefix("Material.")
}

private val materialIcons =
  with(MaterialIcons) {
    listOf(
      Apps,
      Archive,
      ArrowDownward,
      ArrowUpward,
      Badge,
      BlurCircular,
      BlurOn,
      BorderOuter,
      Build,
      CalendarViewWeek,
      CropSquare,
      CurrencyPound,
      DecimalDecrease,
      DecimalIncrease,
      DeleteForever,
      Description,
      Dialogs,
      DragIndicator,
      Fingerprint,
      FormatAlignCenter,
      FormatAlignLeft,
      FormatAlignRight,
      FormatBold,
      FormatItalic,
      FormatListBulleted,
      Home,
      LightMode,
      Link,
      Logout,
      LineEndArrowNotch,
      LineStartArrowNotch,
      Menu,
      Numbers,
      OfflinePin,
      Opacity,
      Palette,
      OpenInNew,
      Pause,
      PlayArrow,
      PostAdd,
      ReceiptLong,
      RoundedCorner,
      Save,
      SaveAs,
      SearchOff,
      Security,
      Share,
      Shuffle,
      Sort,
      SpaceBar,
      Speed125,
      Square,
      SubdirectoryArrowRight,
      SwapHoriz,
      Texture,
      Timer,
      Title,
      UnfoldLess,
      UnfoldMore,
      Undo,
      Window,
      ZoomOut,
    )
  }

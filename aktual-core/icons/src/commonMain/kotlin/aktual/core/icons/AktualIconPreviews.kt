package aktual.core.icons

import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.datasource.CollectionPreviewParameterProvider

@Preview
@Composable
private fun PreviewAktualIcons(@PreviewParameter(AktualIconsProvider::class) icon: ImageVector) =
  MaterialTheme {
    Icon(imageVector = icon, contentDescription = null, tint = White)
  }

private class AktualIconsProvider : CollectionPreviewParameterProvider<ImageVector>(aktualIcons) {
  override fun getDisplayName(index: Int) = aktualIcons[index].name.removePrefix("Aktual.")
}

private val aktualIcons =
  with(AktualIcons) {
    listOf(
      Add,
      AlertTriangle,
      ArrowsSynchronize,
      ArrowThickDown,
      ArrowThickUp,
      Badge,
      Bolt,
      Bookmark,
      Bug,
      Calendar3,
      Check,
      CheckCircle1,
      CheveronDown,
      CheveronDownUp,
      CheveronLeft,
      CheveronRight,
      CheveronUpDown,
      CloseBracket,
      Cloud,
      CloudCheck,
      CloudDownload,
      CloudUnknown,
      CloudUpload,
      CloudWarning,
      Code,
      Cog,
      Copy,
      Delete,
      DotsHorizontalTriple,
      Download,
      Equals,
      ExclamationOutline,
      FileDouble,
      Filter,
      Globe,
      InformationOutline,
      Key,
      LeftArrow2,
      Library,
      LightBulb,
      Location,
      LockClosed,
      Merge,
      MoonStars,
      OpenBracket,
      Pencil1,
      PiggyBank,
      Pin,
      Pylon,
      Question,
      Refresh,
      Reports,
      RightArrow2,
      SearchAlternate,
      Servers,
      SettingsSliderAlternate,
      Split,
      StoreFront,
      Subtract,
      Sum,
      Sun,
      System,
      Tag,
      Trash,
      Tuning,
      Upload,
      User,
      UserGroup,
      ViewHide,
      ViewList,
      ViewShow,
      ViewTile,
      Wallet,
    )
  }

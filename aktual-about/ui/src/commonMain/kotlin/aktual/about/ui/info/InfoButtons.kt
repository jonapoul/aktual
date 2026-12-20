package aktual.about.ui.info

import aktual.core.icons.AktualIcons
import aktual.core.icons.AlertTriangle
import aktual.core.icons.ExclamationOutline
import aktual.core.icons.Refresh
import aktual.core.icons.material.Archive
import aktual.core.icons.material.Description
import aktual.core.icons.material.MaterialIcons
import aktual.core.icons.material.OpenInNew
import aktual.core.icons.material.ReceiptLong
import aktual.core.icons.material.SwapHoriz
import aktual.core.l10n.Strings
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.CardColumn
import aktual.core.ui.ColorParameters
import aktual.core.ui.Dimens
import aktual.core.ui.OnAction
import aktual.core.ui.PreviewWithColors
import aktual.core.ui.RounderCardShape
import aktual.core.ui.SectionLabel
import aktual.core.ui.SettingDivider
import aktual.core.ui.SettingRow
import aktual.theme.Colors
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role.Companion.Button
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter

@Composable
internal fun InfoButtons(onAction: OnAction<InfoAction>, modifier: Modifier = Modifier) =
  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(Dimens.VeryHuge),
  ) {
    InfoSection(Strings.infoSectionHelp) {
      InfoRow(
        modifier = Modifier.testTag(Tags.CheckUpdatesButton),
        icon = AktualIcons.Refresh,
        title = Strings.infoCheckUpdates,
        onClick = { onAction(CheckUpdates) },
      )
      SettingDivider()
      InfoRow(
        modifier = Modifier.testTag(Tags.ReportButton),
        icon = AktualIcons.ExclamationOutline,
        title = Strings.infoReportIssues,
        isExternal = true,
        onClick = { onAction(ReportIssue) },
      )
    }

    InfoSection(Strings.infoSectionDiagnostics) {
      InfoRow(
        icon = MaterialIcons.ReceiptLong,
        title = Strings.infoLogs,
        onClick = { onAction(AppLogs) },
      )
      SettingDivider()
      InfoRow(
        icon = AktualIcons.AlertTriangle,
        title = Strings.infoCrashes,
        onClick = { onAction(ViewCrashReports) },
      )
      SettingDivider()
      InfoRow(
        icon = MaterialIcons.SwapHoriz,
        title = Strings.infoApiCalls,
        onClick = { onAction(ViewApiCalls) },
      )
      SettingDivider()
      InfoRow(
        icon = MaterialIcons.Archive,
        title = Strings.storageToolbar,
        onClick = { onAction(ManageStorage) },
      )
    }

    InfoSection(Strings.infoSectionLegal) {
      InfoRow(
        modifier = Modifier.testTag(Tags.LicensesButton),
        icon = MaterialIcons.Description,
        title = Strings.infoLicenses,
        onClick = { onAction(ViewLicenses) },
      )
    }
  }

/** A [SectionLabel] above a card of [InfoRow]s */
@Composable
internal fun InfoSection(
  title: String,
  modifier: Modifier = Modifier,
  content: @Composable ColumnScope.() -> Unit,
) =
  Column(modifier = modifier.fillMaxWidth()) {
    SectionLabel(title)
    CardColumn(
      modifier = Modifier.fillMaxWidth(),
      shape = RounderCardShape,
      contentPadding = PaddingValues(),
      content = content,
    )
  }

/**
 * A [SettingRow] with a leading icon. Rows opening a web page get an [OpenInNew] icon in place of
 * the chevron.
 */
@Composable
internal fun InfoRow(
  icon: ImageVector,
  title: String,
  modifier: Modifier = Modifier,
  value: String? = null,
  isExternal: Boolean = false,
  onClick: (() -> Unit)? = null,
) =
  SettingRow(
    // Clickable here rather than through SettingRow, so the row is announced as a button
    modifier =
      if (onClick == null) modifier else modifier.clickable(role = Button, onClick = onClick),
    onClick = null,
    showChevron = onClick != null && !isExternal,
  ) {
    Icon(imageVector = icon, contentDescription = null, tint = colors.pillText)

    Column(modifier = Modifier.weight(1f)) {
      Text(
        modifier = Modifier.testTag(Tags.BuildStateItemTitle),
        text = title,
        style = typography.bodyLarge,
        color = colors.pillText,
      )
      if (value != null) {
        Text(
          modifier = Modifier.testTag(Tags.BuildStateItemValue),
          text = value,
          style = typography.labelMedium,
          color = colors.textTertiary,
        )
      }
    }

    if (onClick != null && isExternal) {
      Icon(
        imageVector = MaterialIcons.OpenInNew,
        contentDescription = null,
        tint = colors.tableHeaderText,
      )
    }
  }

@Composable
@Preview(name = "Narrow", widthDp = 300)
@Preview(name = "Wide", widthDp = 800)
@Preview(name = "Big font", widthDp = 300, fontScale = 2f)
private fun PreviewInfoButtons(@PreviewParameter(ColorParameters::class) colors: Colors) =
  PreviewWithColors(colors) { InfoButtons(onAction = {}) }

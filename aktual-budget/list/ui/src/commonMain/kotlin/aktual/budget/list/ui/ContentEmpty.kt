package aktual.budget.list.ui

import aktual.core.icons.Add
import aktual.core.icons.AktualIcons
import aktual.core.icons.Upload
import aktual.core.icons.material.MaterialIcons
import aktual.core.icons.material.OpenInNew
import aktual.core.l10n.Strings
import aktual.core.ui.AktualButton
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.CardRow
import aktual.core.ui.ColorParameters
import aktual.core.ui.Dimens
import aktual.core.ui.OnAction
import aktual.core.ui.PortraitPreview
import aktual.core.ui.PreviewWithColors
import aktual.core.ui.RounderCardShape
import aktual.theme.Colors
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp

@Composable
internal fun ContentEmpty(
  serverName: String,
  onAction: OnAction<ListBudgetsAction>,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 48.dp),
    verticalArrangement = Arrangement.spacedBy(Dimens.VeryLarge),
  ) {
    Text(
      text = Strings.listBudgetsEmptyTitle,
      style = typography.headlineLarge,
      color = colors.pageTextPositive,
    )

    Text(
      modifier = Modifier.padding(bottom = Dimens.VeryLarge),
      text = Strings.listBudgetsEmptyMessage(serverName),
      style = typography.bodyLarge,
      color = colors.pageTextLight,
    )

    EmptyOption(
      icon = AktualIcons.Add,
      title = Strings.commonCreateBudget,
      hint = Strings.listBudgetsEmptyCreateHint,
      onClick = { onAction(CreateBudget) },
    )

    EmptyOption(
      icon = AktualIcons.Upload,
      title = Strings.listBudgetsEmptyImport,
      hint = Strings.listBudgetsEmptyImportHint,
      onClick = { onAction(ImportBudget) },
    )

    EmptyOption(
      icon = MaterialIcons.OpenInNew,
      title = Strings.listBudgetsEmptyBrowser,
      hint = Strings.listBudgetsEmptyBrowserHint,
      onClick = { onAction(OpenInBrowser) },
    )

    Text(
      modifier = Modifier.padding(top = Dimens.VeryLarge),
      text = Strings.listBudgetsEmptyExpected,
      style = typography.bodyMedium,
      color = colors.pageTextLight,
    )

    // Signing out keeps the server below the login screen, so back from there changes it
    AktualButton(
      text = Strings.listBudgetsSwitchServerOrUser,
      kind = Bare,
      onClick = { onAction(SignOut) },
    )
  }
}

@Composable
private fun EmptyOption(icon: ImageVector, title: String, hint: String, onClick: () -> Unit) =
  CardRow(
    modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp),
    shape = RounderCardShape,
    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
    onClick = onClick,
    horizontalArrangement = Arrangement.spacedBy(14.dp),
    verticalAlignment = CenterVertically,
  ) {
    Box(
      modifier =
        Modifier.size(40.dp)
          .background(colors.pageTextPositive.copy(alpha = ICON_ALPHA), CircleShape),
      contentAlignment = Center,
    ) {
      Icon(
        modifier = Modifier.size(22.dp),
        imageVector = icon,
        contentDescription = null,
        tint = colors.pageTextPositive,
      )
    }

    Column(modifier = Modifier.weight(1f)) {
      Text(text = title, style = NameStyle, color = colors.pageText)
      Text(
        modifier = Modifier.padding(top = 2.dp),
        text = hint,
        style = typography.bodySmall,
        color = colors.pageTextLight,
      )
    }
  }

private const val ICON_ALPHA = 0.14f

@PortraitPreview
@Composable
private fun PreviewContentEmpty(@PreviewParameter(ColorParameters::class) colors: Colors) =
  PreviewWithColors(colors) { ContentEmpty(serverName = "budget.example.com", onAction = {}) }

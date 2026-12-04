package aktual.budget.list.ui

import aktual.core.icons.AktualIcons
import aktual.core.icons.Cloud
import aktual.core.icons.Cog
import aktual.core.icons.DotsHorizontalTriple
import aktual.core.icons.InformationOutline
import aktual.core.icons.Key
import aktual.core.icons.Reports
import aktual.core.icons.Upload
import aktual.core.icons.UserGroup
import aktual.core.l10n.Strings
import aktual.core.ui.AktualDropdownMenu
import aktual.core.ui.AktualDropdownMenuItem
import aktual.core.ui.AktualIconButton
import aktual.core.ui.OnAction
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
internal expect fun TopBarActions(
  canManageUsers: Boolean,
  passwordNeedsUpgrade: Boolean,
  onAction: OnAction<ListBudgetsAction>,
)

@Composable
internal fun SettingsButton(onAction: OnAction<ListBudgetsAction>, modifier: Modifier = Modifier) =
  AktualIconButton(
    kind = Normal,
    modifier = modifier,
    onClick = { onAction(OpenSettings) },
    imageVector = AktualIcons.Cog,
    contentDescription = Strings.listBudgetsSettings,
  )

@Composable
internal fun MoreButton(onClick: () -> Unit, modifier: Modifier = Modifier) =
  AktualIconButton(
    kind = Normal,
    modifier = modifier,
    onClick = onClick,
    imageVector = AktualIcons.DotsHorizontalTriple,
    contentDescription = Strings.listBudgetsMenu,
  )

@Composable
internal fun MoreMenu(
  showMenu: Boolean,
  canManageUsers: Boolean,
  onAction: OnAction<ListBudgetsAction>,
  onDismissRequest: () -> Unit,
  modifier: Modifier = Modifier,
) {
  AktualDropdownMenu(
    modifier = modifier,
    expanded = showMenu,
    onDismissRequest = onDismissRequest,
  ) {
    val importText = Strings.listBudgetsImport
    AktualDropdownMenuItem(
      text = { Text(importText) },
      onClick = {
        onDismissRequest()
        onAction(ImportBudget)
      },
      leadingIcon = { Icon(AktualIcons.Upload, contentDescription = importText) },
    )

    val serverText = Strings.listBudgetsChangeServer
    AktualDropdownMenuItem(
      text = { Text(serverText) },
      onClick = {
        onDismissRequest()
        onAction(LogOut)
      },
      leadingIcon = { Icon(AktualIcons.Cloud, contentDescription = serverText) },
    )

    val passwordText = Strings.listBudgetsChangePassword
    AktualDropdownMenuItem(
      text = { Text(passwordText) },
      onClick = {
        onDismissRequest()
        onAction(ChangePassword)
      },
      leadingIcon = { Icon(AktualIcons.Key, contentDescription = passwordText) },
    )

    if (canManageUsers) {
      val usersText = Strings.usersTitle
      AktualDropdownMenuItem(
        text = { Text(usersText) },
        onClick = {
          onDismissRequest()
          onAction(OpenUsers)
        },
        leadingIcon = { Icon(AktualIcons.UserGroup, contentDescription = usersText) },
      )
    }

    val metricsText = Strings.metricsToolbar
    AktualDropdownMenuItem(
      text = { Text(metricsText) },
      onClick = {
        onDismissRequest()
        onAction(OpenServerMetrics)
      },
      leadingIcon = { Icon(AktualIcons.Reports, contentDescription = metricsText) },
    )

    val aboutText = Strings.listBudgetsAbout
    AktualDropdownMenuItem(
      text = { Text(aboutText) },
      onClick = {
        onDismissRequest()
        onAction(OpenAbout)
      },
      leadingIcon = { Icon(AktualIcons.InformationOutline, contentDescription = aboutText) },
    )
  }
}

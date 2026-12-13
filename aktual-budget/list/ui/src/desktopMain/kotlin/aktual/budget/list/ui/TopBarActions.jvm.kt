package aktual.budget.list.ui

import aktual.core.icons.AktualIcons
import aktual.core.icons.Refresh
import aktual.core.l10n.Strings
import aktual.core.ui.AktualIconButton
import aktual.core.ui.OnAction
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

@Composable
internal actual fun TopBarActions(
  canChangePassword: Boolean,
  canManageUsers: Boolean,
  passwordNeedsUpgrade: Boolean,
  onAction: OnAction<ListBudgetsAction>,
) = Row {
  if (passwordNeedsUpgrade) {
    PasswordWarningButton(onAction = onAction)
  }

  AktualIconButton(
    kind = Normal,
    onClick = { onAction(Reload) },
    imageVector = AktualIcons.Refresh,
    contentDescription = Strings.listBudgetsRefresh,
  )

  SettingsButton(onAction = onAction)

  var showMenu by remember { mutableStateOf(false) }
  MoreButton(onClick = { showMenu = !showMenu })

  MoreMenu(
    showMenu = showMenu,
    canChangePassword = canChangePassword,
    canManageUsers = canManageUsers,
    onAction = onAction,
    onDismissRequest = { showMenu = false },
  )
}

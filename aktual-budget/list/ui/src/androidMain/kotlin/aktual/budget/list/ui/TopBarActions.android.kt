package aktual.budget.list.ui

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

package aktual.budget.list.ui

import aktual.core.icons.AktualIcons
import aktual.core.icons.Refresh
import aktual.core.l10n.Strings
import aktual.core.ui.AktualIconButton
import aktual.core.ui.Dimens
import aktual.core.ui.OnAction
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier

@Composable
internal actual fun TopBarActions(
  canChangePassword: Boolean,
  canManageUsers: Boolean,
  passwordNeedsUpgrade: Boolean,
  onAction: OnAction<ListBudgetsAction>,
) = Row {
  if (passwordNeedsUpgrade) {
    PasswordWarningButton(
      modifier = Modifier.padding(horizontal = Dimens.Medium),
      onAction = onAction,
    )
  }

  AktualIconButton(
    kind = Normal,
    modifier = Modifier.padding(horizontal = Dimens.Medium),
    onClick = { onAction(Reload) },
    imageVector = AktualIcons.Refresh,
    contentDescription = Strings.listBudgetsRefresh,
  )

  SettingsButton(modifier = Modifier.padding(horizontal = Dimens.Medium), onAction = onAction)

  var showMenu by remember { mutableStateOf(false) }
  MoreButton(
    modifier = Modifier.padding(horizontal = Dimens.Medium),
    onClick = { showMenu = !showMenu },
  )

  MoreMenu(
    showMenu = showMenu,
    canChangePassword = canChangePassword,
    canManageUsers = canManageUsers,
    onAction = onAction,
    onDismissRequest = { showMenu = false },
  )
}

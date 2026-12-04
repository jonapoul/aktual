package aktual.budget.list.ui

import aktual.account.components.PasswordWarningDialog
import aktual.core.icons.AktualIcons
import aktual.core.icons.AlertTriangle
import aktual.core.l10n.Strings
import aktual.core.ui.AktualIconButton
import aktual.core.ui.OnAction
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier

@Composable
internal fun PasswordWarningButton(
  onAction: OnAction<ListBudgetsAction>,
  modifier: Modifier = Modifier,
) {
  var showDialog by remember { mutableStateOf(false) }

  AktualIconButton(
    kind = Normal,
    modifier = modifier,
    onClick = { showDialog = true },
    imageVector = AktualIcons.AlertTriangle,
    contentDescription = Strings.passwordWarningTitle,
  )

  if (showDialog) {
    PasswordWarningDialog(
      onSignOut = {
        showDialog = false
        onAction(SignOut)
      },
      onDismiss = { showDialog = false },
    )
  }
}

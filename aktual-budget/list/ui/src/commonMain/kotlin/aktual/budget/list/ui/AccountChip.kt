package aktual.budget.list.ui

import aktual.core.icons.AktualIcons
import aktual.core.icons.CheveronDown
import aktual.core.icons.Cloud
import aktual.core.icons.User
import aktual.core.icons.material.Logout
import aktual.core.icons.material.MaterialIcons
import aktual.core.l10n.Strings
import aktual.core.ui.AktualDropdownMenu
import aktual.core.ui.AktualDropdownMenuItem
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.ButtonShape
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.Dimens
import aktual.core.ui.OnAction
import aktual.core.ui.PreviewWithColorParams
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp

/** The server and signed-in user. Tapping it offers switching server or signing out. */
@Composable
internal fun AccountChip(
  serverName: String,
  userName: String?,
  onAction: OnAction<ListBudgetsAction>,
  modifier: Modifier = Modifier,
) {
  var showMenu by remember { mutableStateOf(false) }
  Box(modifier = modifier) {
    val description = Strings.listBudgetsAccount
    Row(
      modifier =
        Modifier.clip(ButtonShape)
          .clickable { showMenu = true }
          .semantics { contentDescription = description }
          .heightIn(min = 36.dp)
          .padding(horizontal = Dimens.Large, vertical = Dimens.Medium),
      verticalAlignment = CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(Dimens.Large),
    ) {
      ChipPart(icon = AktualIcons.Cloud, text = serverName)
      if (userName != null) ChipPart(icon = AktualIcons.User, text = userName)
      Icon(
        modifier = Modifier.size(14.dp),
        imageVector = AktualIcons.CheveronDown,
        contentDescription = null,
        tint = colors.pageTextLight,
      )
    }

    AktualDropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
      MenuItem(
        text = Strings.listBudgetsSwitchServer,
        icon = AktualIcons.Cloud,
        onClick = {
          showMenu = false
          onAction(LogOut)
        },
      )
      MenuItem(
        text = Strings.commonSignOut,
        icon = MaterialIcons.Logout,
        onClick = {
          showMenu = false
          onAction(SignOut)
        },
      )
    }
  }
}

@Composable
private fun ChipPart(icon: ImageVector, text: String) =
  Row(
    verticalAlignment = CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(Dimens.Medium),
  ) {
    Icon(
      modifier = Modifier.size(16.dp),
      imageVector = icon,
      contentDescription = null,
      tint = colors.pageTextLight,
    )
    Text(text = text, style = typography.bodySmall, color = colors.pageTextLight, maxLines = 1)
  }

@Composable
private fun MenuItem(text: String, icon: ImageVector, onClick: () -> Unit) =
  AktualDropdownMenuItem(
    text = { Text(text) },
    onClick = onClick,
    leadingIcon = { Icon(icon, contentDescription = null) },
  )

@Preview
@Composable
private fun PreviewAccountChip(
  @PreviewParameter(AccountChipProvider::class) params: ColorParams<String?>,
) =
  PreviewWithColorParams(params) {
    AccountChip(serverName = "budget.example.com", userName = this, onAction = {})
  }

private class AccountChipProvider : ColorParamsProvider<String?>("Jon", null)

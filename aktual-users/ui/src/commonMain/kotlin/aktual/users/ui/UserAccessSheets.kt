package aktual.users.ui

import aktual.api.model.admin.UserId
import aktual.core.l10n.Strings
import aktual.core.ui.AktualButton
import aktual.core.ui.AktualProgressIndicator
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.Dimens
import aktual.core.ui.HostedSheet
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.SheetHost
import aktual.users.vm.AccessItem
import aktual.users.vm.ChangeFailure
import aktual.users.vm.GrantAccess
import aktual.users.vm.RevokeAccess
import aktual.users.vm.UserAccessSheet
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEach
import kotlinx.collections.immutable.persistentListOf

@Composable
internal fun UserAccessSheets(
  sheet: UserAccessSheet?,
  onGrant: (AccessItem) -> Unit,
  onConfirmRevoke: () -> Unit,
  onDismiss: () -> Unit,
) {
  // Keeps the last sheet on screen while it slides away after the VM clears it, e.g. on granting
  var lastShown by remember { mutableStateOf(sheet) }
  SideEffect { if (sheet != null) lastShown = sheet }
  val current = sheet ?: lastShown ?: return

  SheetHost(
    onDismiss = {
      lastShown = null
      onDismiss()
    },
  ) { host ->
    if (sheet == null) {
      DisposableEffect(host) {
        host.dismiss()
        onDispose {}
      }
    }

    when (current) {
      is GrantAccess ->
        HostedSheet(onDismiss = host.dismiss) {
          GrantAccessSheetContent(current, onGrant, onCancel = { close() })
        }

      is RevokeAccess ->
        HostedSheet(onDismiss = host.dismiss) {
          RevokeAccessSheetContent(current, onConfirmRevoke, onCancel = { close() })
        }
    }
  }
}

@Composable
private fun GrantAccessSheetContent(
  sheet: GrantAccess,
  onGrant: (AccessItem) -> Unit,
  onCancel: () -> Unit,
) =
  UsersSheetPage(
    title = Strings.userAccessGrantTitle,
    buttons = {
      AktualButton(
        modifier = Modifier.weight(1f),
        text = Strings.userAccessCancel,
        variant = Secondary,
        onClick = onCancel,
      )
    },
  ) {
    if (sheet.available.isEmpty()) {
      Text(text = Strings.userAccessGrantEmpty, style = typography.bodyMedium)
    } else {
      HintText(Strings.userAccessGrantMessage)
      Column(verticalArrangement = Arrangement.spacedBy(Dimens.ListItemSpacing)) {
        sheet.available.fastForEach { user ->
          val isBusy = sheet.busyId == user.id
          AccessRow(
            user = user,
            onClick = { onGrant(user) }.takeIf { sheet.busyId == null },
            onClickLabel = Strings.userAccessGrantClickLabel,
            trailing = {
              if (isBusy) {
                AktualProgressIndicator(size = 32.dp)
              }
            },
          )
        }
      }
    }
    sheet.failure?.let { ErrorText(it.accessText()) }
  }

@Composable
private fun RevokeAccessSheetContent(
  sheet: RevokeAccess,
  onConfirm: () -> Unit,
  onCancel: () -> Unit,
) =
  UsersSheetPage(
    title = Strings.userAccessRevokeTitle,
    buttons = {
      AktualButton(
        modifier = Modifier.weight(1f),
        text = Strings.userAccessCancel,
        variant = Secondary,
        onClick = onCancel,
      )
      AktualButton(
        modifier = Modifier.weight(1f),
        kind = Destructive,
        text = Strings.userAccessRevoke,
        isLoading = sheet.isBusy,
        onClick = onConfirm,
      )
    },
  ) {
    Text(
      text = Strings.userAccessRevokeMessage(sheet.user.displayName ?: sheet.user.userName),
      style = typography.bodyMedium,
    )
    sheet.failure?.let { ErrorText(it.accessText()) }
  }

@Composable
private fun ChangeFailure.accessText(): String =
  when (val reason = reason) {
    null -> Strings.usersFailureNoReason
    Unauthorized -> Strings.usersFailureUnauthorized
    TokenExpired -> Strings.usersFailureTokenExpired
    Forbidden,
    FileDenied -> Strings.userAccessFailureForbidden
    InvalidFileId -> Strings.userAccessFailureInvalidFile
    UserCantBeEmpty -> Strings.userAccessFailureUserEmpty
    NotAllDeleted -> Strings.userAccessFailureNotAllRevoked
    else -> Strings.usersFailureOther(reason.reason)
  }

@Preview
@Composable
private fun PreviewGrantAccessSheet(
  @PreviewParameter(GrantAccessProvider::class) params: ColorParams<GrantAccess>,
) =
  PreviewWithColorParams(params) {
    GrantAccessSheetContent(sheet = this, onGrant = {}, onCancel = {})
  }

private class GrantAccessProvider :
  ColorParamsProvider<GrantAccess>(
    GrantAccess(PREVIEW_AVAILABLE),
    GrantAccess(PREVIEW_AVAILABLE, busyId = UserId("3")),
    GrantAccess(PREVIEW_AVAILABLE, failure = ChangeFailure(FileDenied)),
    GrantAccess(persistentListOf()),
  )

@Preview
@Composable
private fun PreviewRevokeAccessSheet(
  @PreviewParameter(RevokeAccessProvider::class) params: ColorParams<RevokeAccess>,
) =
  PreviewWithColorParams(params) {
    RevokeAccessSheetContent(sheet = this, onConfirm = {}, onCancel = {})
  }

private class RevokeAccessProvider :
  ColorParamsProvider<RevokeAccess>(
    RevokeAccess(PREVIEW_ACCESS_USER),
    RevokeAccess(PREVIEW_ACCESS_USER, isBusy = true),
    RevokeAccess(PREVIEW_ACCESS_USER, failure = ChangeFailure(reason = null)),
  )

private val PREVIEW_AVAILABLE =
  persistentListOf(
    PREVIEW_ACCESS_USER,
    PREVIEW_ACCESS_USER.copy(id = UserId("3"), userName = "carol", displayName = "Carol"),
  )

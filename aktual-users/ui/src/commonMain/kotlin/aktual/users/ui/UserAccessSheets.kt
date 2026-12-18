package aktual.users.ui

import aktual.core.l10n.Strings
import aktual.core.model.UserId
import aktual.core.ui.AktualButton
import aktual.core.ui.AktualProgressIndicator
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.Dimens
import aktual.core.ui.HostedSheet
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.SheetHost
import aktual.core.ui.SheetPage
import aktual.core.ui.radioButton
import aktual.users.vm.AccessItem
import aktual.users.vm.ChangeFailure
import aktual.users.vm.GrantAccess
import aktual.users.vm.RevokeAccess
import aktual.users.vm.TransferOwnership
import aktual.users.vm.UserAccessSheet
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.RadioButton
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
  onSelectOwner: (AccessItem) -> Unit,
  onConfirmTransfer: () -> Unit,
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

      is TransferOwnership ->
        HostedSheet(onDismiss = host.dismiss) {
          TransferOwnershipSheetContent(
            sheet = current,
            onSelect = onSelectOwner,
            onConfirm = onConfirmTransfer,
            onCancel = { close() },
          )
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
  SheetPage(
    title = Strings.userAccessGrantTitle,
    buttons = {
      AktualButton(
        modifier = Modifier.weight(1f),
        text = Strings.commonCancel,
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
  SheetPage(
    title = Strings.userAccessRevokeTitle,
    buttons = {
      AktualButton(
        modifier = Modifier.weight(1f),
        text = Strings.commonCancel,
        variant = Secondary,
        onClick = onCancel,
      )
      AktualButton(
        modifier = Modifier.weight(1f),
        kind = Destructive,
        text = Strings.commonRevoke,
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
private fun TransferOwnershipSheetContent(
  sheet: TransferOwnership,
  onSelect: (AccessItem) -> Unit,
  onConfirm: () -> Unit,
  onCancel: () -> Unit,
) =
  SheetPage(
    title = Strings.userAccessTransferTitle,
    buttons = {
      AktualButton(
        modifier = Modifier.weight(1f),
        text = Strings.commonCancel,
        variant = Secondary,
        onClick = onCancel,
      )
      if (sheet.candidates.isNotEmpty()) {
        AktualButton(
          modifier = Modifier.weight(1f),
          kind = Destructive,
          text = Strings.userAccessTransferConfirm,
          isEnabled = sheet.selectedId != null,
          isLoading = sheet.isBusy,
          onClick = onConfirm,
        )
      }
    },
  ) {
    if (sheet.candidates.isEmpty()) {
      Text(text = Strings.userAccessTransferEmpty, style = typography.bodyMedium)
    } else {
      HintText(Strings.userAccessTransferMessage)
      Column(verticalArrangement = Arrangement.spacedBy(Dimens.ListItemSpacing)) {
        sheet.candidates.fastForEach { user ->
          AccessRow(
            user = user,
            onClick = { onSelect(user) }.takeIf { !sheet.isBusy },
            trailing = {
              RadioButton(
                selected = sheet.selectedId == user.id,
                onClick = null,
                colors = colors.radioButton(),
              )
            },
          )
        }
      }
      ErrorText(Strings.userAccessTransferWarning)
      if (sheet.losesAccess) ErrorText(Strings.userAccessTransferLosesAccess)
    }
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
    NewUserNotFound -> Strings.userAccessFailureNewUserNotFound
    else -> Strings.usersFailureOther(reason.reason)
  }

@Preview
@Composable
private fun PreviewGrantAccessSheet(
  @PreviewParameter(GrantAccessProvider::class) params: ColorParams<GrantAccess>,
) =
  PreviewWithColorParams(params, isModal = true) {
    GrantAccessSheetContent(sheet = this, onGrant = {}, onCancel = {})
  }

private class GrantAccessProvider :
  ColorParamsProvider<GrantAccess>(
    "Default" to GrantAccess(PREVIEW_AVAILABLE),
    "Busy" to GrantAccess(PREVIEW_AVAILABLE, busyId = UserId("3")),
    "Failure" to GrantAccess(PREVIEW_AVAILABLE, failure = ChangeFailure(FileDenied)),
    "No users" to GrantAccess(persistentListOf()),
  )

@Preview
@Composable
private fun PreviewRevokeAccessSheet(
  @PreviewParameter(RevokeAccessProvider::class) params: ColorParams<RevokeAccess>,
) =
  PreviewWithColorParams(params, isModal = true) {
    RevokeAccessSheetContent(sheet = this, onConfirm = {}, onCancel = {})
  }

private class RevokeAccessProvider :
  ColorParamsProvider<RevokeAccess>(
    "Default" to RevokeAccess(PREVIEW_ACCESS_USER),
    "Busy" to RevokeAccess(PREVIEW_ACCESS_USER, isBusy = true),
    "Failure" to RevokeAccess(PREVIEW_ACCESS_USER, failure = ChangeFailure(reason = null)),
  )

@Preview
@Composable
private fun PreviewTransferOwnershipSheet(
  @PreviewParameter(TransferOwnershipProvider::class) params: ColorParams<TransferOwnership>,
) =
  PreviewWithColorParams(params, isModal = true) {
    TransferOwnershipSheetContent(sheet = this, onSelect = {}, onConfirm = {}, onCancel = {})
  }

private class TransferOwnershipProvider :
  ColorParamsProvider<TransferOwnership>(
    "Default" to TransferOwnership(PREVIEW_AVAILABLE, losesAccess = false),
    "Loses access" to
      TransferOwnership(PREVIEW_AVAILABLE, losesAccess = true, selectedId = UserId("3")),
    "Busy" to
      TransferOwnership(
        PREVIEW_AVAILABLE,
        losesAccess = false,
        selectedId = UserId("3"),
        isBusy = true,
      ),
    "Failure" to
      TransferOwnership(
        PREVIEW_AVAILABLE,
        losesAccess = false,
        selectedId = UserId("3"),
        failure = ChangeFailure(NewUserNotFound),
      ),
    "No users" to TransferOwnership(persistentListOf(), losesAccess = false),
  )

private val PREVIEW_AVAILABLE =
  persistentListOf(
    PREVIEW_ACCESS_USER,
    PREVIEW_ACCESS_USER.copy(id = UserId("3"), userName = "carol", displayName = "Carol"),
  )

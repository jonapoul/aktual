package aktual.users.ui

import aktual.api.model.admin.UserId
import aktual.core.l10n.Strings
import aktual.core.model.PossibleRole
import aktual.core.ui.AktualButton
import aktual.core.ui.AktualSlidingToggleButton
import aktual.core.ui.AktualTextField
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.HostedSheet
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.SheetHost
import aktual.core.ui.disabledIf
import aktual.core.ui.keyboardFocusRequester
import aktual.core.ui.switch
import aktual.core.ui.verticalScrollWithBar
import aktual.users.vm.ChangeFailure
import aktual.users.vm.DeleteUser
import aktual.users.vm.EditUser
import aktual.users.vm.UserItem
import aktual.users.vm.UsersSheet
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf

// Deleting from the edit sheet swaps pages inside one sheet
@Composable
internal fun UsersSheets(
  sheet: UsersSheet?,
  onSave: (userName: String, displayName: String, role: PossibleRole, isEnabled: Boolean) -> Unit,
  onDelete: (UserItem) -> Unit,
  onConfirmDelete: () -> Unit,
  onDismiss: () -> Unit,
) {
  // Keeps the last sheet on screen while it slides away after the VM clears it, e.g. on saving
  var lastShown by remember { mutableStateOf(sheet) }
  SideEffect { if (sheet != null) lastShown = sheet }
  val current = sheet ?: lastShown ?: return

  SheetHost(
    onDismiss = {
      lastShown = null
      onDismiss()
    },
    // A stray swipe shouldn't lose what's been typed
    isDismissible = current is DeleteUser,
  ) { host ->
    if (sheet == null) {
      DisposableEffect(host) {
        host.dismiss()
        onDispose {}
      }
    }

    when (current) {
      is EditUser ->
        HostedSheet(onDismiss = host.dismiss) {
          EditUserSheet(current, onSave, onDelete, onCancel = { close() })
        }

      is DeleteUser ->
        HostedSheet(onDismiss = host.dismiss) {
          DeleteUserSheetContent(current, onConfirmDelete, onCancel = { close() })
        }
    }
  }
}

@Composable
private fun EditUserSheet(
  sheet: EditUser,
  onSave: (userName: String, displayName: String, role: PossibleRole, isEnabled: Boolean) -> Unit,
  onDelete: (UserItem) -> Unit,
  onCancel: () -> Unit,
) {
  val user = sheet.user
  var role by rememberSaveable { mutableStateOf(user?.role.editable()) }
  var isEnabled by rememberSaveable { mutableStateOf(user?.isEnabled ?: true) }
  EditUserSheetContent(
    sheet = sheet,
    userName = rememberTextFieldState(user?.userName.orEmpty()),
    displayName = rememberTextFieldState(user?.displayName.orEmpty()),
    role = role,
    onRoleChange = { role = it },
    isEnabled = isEnabled,
    onEnabledChange = { isEnabled = it },
    onSave = onSave,
    onDelete = onDelete,
    onCancel = onCancel,
  )
}

@Composable
private fun EditUserSheetContent(
  sheet: EditUser,
  userName: TextFieldState,
  displayName: TextFieldState,
  role: PossibleRole,
  onRoleChange: (PossibleRole) -> Unit,
  isEnabled: Boolean,
  onEnabledChange: (Boolean) -> Unit,
  onSave: (userName: String, displayName: String, role: PossibleRole, isEnabled: Boolean) -> Unit,
  onDelete: (UserItem) -> Unit,
  onCancel: () -> Unit,
) {
  val user = sheet.user
  val isOwner = user?.isOwner == true
  val canSave = userName.text.isNotBlank() && !sheet.isBusy
  val save = { onSave(userName.text.toString(), displayName.text.toString(), role, isEnabled) }

  UsersSheetPage(
    title = if (user == null) Strings.usersAddTitle else Strings.usersEditTitle,
    buttons = {
      AktualButton(
        modifier = Modifier.weight(1f),
        text = Strings.usersCancel,
        variant = Secondary,
        onClick = onCancel,
      )
      AktualButton(
        modifier = Modifier.weight(1f),
        kind = Primary,
        text = if (user == null) Strings.usersAdd else Strings.usersSave,
        isEnabled = canSave,
        isLoading = sheet.isBusy,
        onClick = save,
      )
    },
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(HintSpacing)) {
      AktualTextField(
        modifier = Modifier.fillMaxWidth().focusRequester(keyboardFocusRequester()),
        state = userName,
        isEnabled = !sheet.isBusy,
        placeholderText = Strings.usersUserName,
        singleLine = true,
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = Next),
      )
      HintText(Strings.usersUserNameMessage)
      if (isOwner) {
        Text(
          text = Strings.usersOwnerWarning,
          style = typography.bodySmall,
          color = colors.warningText,
        )
      }
    }

    Column(verticalArrangement = Arrangement.spacedBy(HintSpacing)) {
      AktualTextField(
        modifier = Modifier.fillMaxWidth(),
        state = displayName,
        isEnabled = !sheet.isBusy,
        placeholderText = Strings.usersDisplayName,
        singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = Words, imeAction = Done),
        onKeyboardAction = { if (canSave) save() },
      )
      HintText(Strings.usersDisplayNameMessage)
    }

    Column(verticalArrangement = Arrangement.spacedBy(HintSpacing)) {
      Text(
        text = Strings.usersRole,
        style = typography.bodyMedium,
        color = colors.text.disabledIf(isOwner),
      )
      AktualSlidingToggleButton(
        selected = role,
        options = EditableRoles,
        onSelect = onRoleChange,
        isEnabled = !isOwner && !sheet.isBusy,
        string = { it.label() },
      )
      HintText(
        when (role) {
          Admin -> Strings.usersRoleAdminMessage
          Basic,
          Unknown -> Strings.usersRoleBasicMessage
        },
      )
    }

    EnabledRow(
      checked = isEnabled,
      enabled = !isOwner && !sheet.isBusy,
      onCheckedChange = onEnabledChange,
    )

    sheet.failure?.let { ErrorText(it.text()) }

    if (user != null && !user.isOwner && !user.isCurrentUser) {
      AktualButton(
        modifier = Modifier.fillMaxWidth(),
        kind = Destructive,
        variant = Secondary,
        text = Strings.usersDelete,
        isEnabled = !sheet.isBusy,
        onClick = { onDelete(user) },
      )
    }
  }
}

@Composable
private fun EnabledRow(
  checked: Boolean,
  enabled: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
) =
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .toggleable(
          value = checked,
          enabled = enabled,
          role = Role.Switch,
          onValueChange = onCheckedChange,
        ),
    verticalAlignment = CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = Strings.usersEnabled,
        style = typography.bodyMedium,
        color = colors.text.disabledIf(!enabled),
      )
      Text(
        text = Strings.usersEnabledMessage,
        style = typography.bodySmall,
        color = colors.textTertiary.disabledIf(!enabled),
      )
    }

    Switch(checked = checked, onCheckedChange = null, colors = colors.switch(), enabled = enabled)
  }

@Composable
private fun DeleteUserSheetContent(
  sheet: DeleteUser,
  onConfirm: () -> Unit,
  onCancel: () -> Unit,
) =
  UsersSheetPage(
    title = Strings.usersDeleteTitle,
    buttons = {
      AktualButton(
        modifier = Modifier.weight(1f),
        text = Strings.usersCancel,
        variant = Secondary,
        onClick = onCancel,
      )
      AktualButton(
        modifier = Modifier.weight(1f),
        kind = Destructive,
        text = Strings.usersDelete,
        isLoading = sheet.isBusy,
        onClick = onConfirm,
      )
    },
  ) {
    Text(
      text = Strings.usersDeleteMessage(sheet.user.displayName ?: sheet.user.userName),
      style = typography.bodyMedium,
    )
    sheet.failure?.let { ErrorText(it.text()) }
  }

@Composable
private fun UsersSheetPage(
  title: String,
  buttons: @Composable RowScope.() -> Unit,
  content: @Composable ColumnScope.() -> Unit,
) =
  Column(
    modifier =
      Modifier.fillMaxWidth()
        .verticalScrollWithBar()
        .padding(horizontal = SheetPadding)
        .padding(bottom = SheetPadding),
    verticalArrangement = Arrangement.spacedBy(SheetSpacing),
  ) {
    Text(text = title, style = typography.headlineSmall)
    content()
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(ButtonSpacing),
      content = buttons,
    )
  }

@Composable
private fun HintText(text: String) =
  Text(text = text, style = typography.bodySmall, color = colors.textTertiary)

@Composable
private fun ErrorText(text: String) =
  Text(text = text, style = typography.bodySmall, color = colors.errorText)

@Composable
private fun ChangeFailure.text(): String =
  when (val reason = reason) {
    null -> Strings.usersFailureNoReason
    Unauthorized -> Strings.usersFailureUnauthorized
    TokenExpired -> Strings.usersFailureTokenExpired
    Forbidden,
    NotAdmin -> Strings.usersFailureForbidden
    UserCantBeEmpty -> Strings.usersFailureUserEmpty
    RoleCantBeEmpty -> Strings.usersFailureRoleEmpty
    UserAlreadyExists -> Strings.usersFailureUserExists
    CannotFindUserToUpdate -> Strings.usersFailureUserNotFound
    NotAllDeleted -> Strings.usersFailureNotAllDeleted
    RoleDoesNotExist -> Strings.usersFailureRoleNotFound
    else -> Strings.usersFailureOther(reason.reason)
  }

// Users without a known role edit as Basic, like upstream
private fun PossibleRole?.editable(): PossibleRole =
  when (this) {
    Admin -> Admin
    Basic,
    Unknown,
    null -> Basic
  }

private val EditableRoles = persistentListOf(PossibleRole.Basic, PossibleRole.Admin)

private val SheetPadding = 20.dp
private val SheetSpacing = 16.dp
private val ButtonSpacing = 12.dp
private val HintSpacing = 6.dp

@Preview
@Composable
private fun PreviewEditUserSheet(
  @PreviewParameter(EditUserProvider::class) params: ColorParams<EditUser>,
) =
  PreviewWithColorParams(params) {
    EditUserSheetContent(
      sheet = this,
      userName = rememberTextFieldState(user?.userName.orEmpty()),
      displayName = rememberTextFieldState(user?.displayName.orEmpty()),
      role = user?.role.editable(),
      onRoleChange = {},
      isEnabled = user?.isEnabled ?: true,
      onEnabledChange = {},
      onSave = { _, _, _, _ -> },
      onDelete = {},
      onCancel = {},
    )
  }

private class EditUserProvider :
  ColorParamsProvider<EditUser>(
    EditUser(),
    EditUser(PREVIEW_SHEET_USER),
    EditUser(PREVIEW_SHEET_USER.copy(isOwner = true, role = Admin)),
    EditUser(PREVIEW_SHEET_USER, isBusy = true),
    EditUser(failure = ChangeFailure(UserAlreadyExists)),
  )

@Preview
@Composable
private fun PreviewDeleteUserSheet(
  @PreviewParameter(DeleteUserProvider::class) params: ColorParams<DeleteUser>,
) =
  PreviewWithColorParams(params) {
    DeleteUserSheetContent(sheet = this, onConfirm = {}, onCancel = {})
  }

private class DeleteUserProvider :
  ColorParamsProvider<DeleteUser>(
    DeleteUser(PREVIEW_SHEET_USER),
    DeleteUser(PREVIEW_SHEET_USER, isBusy = true),
    DeleteUser(PREVIEW_SHEET_USER, failure = ChangeFailure(reason = null)),
  )

private val PREVIEW_SHEET_USER =
  UserItem(
    id = UserId("2"),
    userName = "bob",
    displayName = "Bob",
    role = Basic,
    isEnabled = true,
    isOwner = false,
    isCurrentUser = false,
  )

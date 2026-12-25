package aktual.budget.accounts.ui.manage

import aktual.budget.accounts.components.CloseAccountSheet
import aktual.budget.accounts.components.EditAccountSheet
import aktual.budget.accounts.components.FieldLabel
import aktual.budget.accounts.vm.close.CloseAccountEvent
import aktual.budget.accounts.vm.manage.AccountGroupItem
import aktual.budget.accounts.vm.manage.ManageAccountsState
import aktual.budget.accounts.vm.manage.ManagedAccount
import aktual.budget.accounts.vm.manage.Success
import aktual.budget.accounts.vm.manage.isGroupNameTaken
import aktual.budget.model.Amount.Companion.Zero
import aktual.core.icons.AktualIcons
import aktual.core.icons.Pencil1
import aktual.core.icons.Trash
import aktual.core.icons.material.Archive
import aktual.core.icons.material.MaterialIcons
import aktual.core.icons.material.ReceiptLong
import aktual.core.l10n.Plurals
import aktual.core.l10n.Strings
import aktual.core.ui.AktualAlertDialog
import aktual.core.ui.AktualTextField
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.BottomSheetListItem
import aktual.core.ui.DialogTextButton
import aktual.core.ui.Dimens
import aktual.core.ui.HostedSheet
import aktual.core.ui.OnAction
import aktual.core.ui.SheetHost
import aktual.core.ui.formattedText
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow.Companion.Ellipsis

@Composable
internal fun ManageOverlays(
  overlay: ManageOverlay,
  state: ManageAccountsState,
  onDismiss: () -> Unit,
  onAction: OnAction<ManageAccountsAction>,
  onClose: (CloseAccountEvent.Closed) -> Unit,
  onDelete: (CloseAccountEvent.Deleted) -> Unit,
) {
  val loaded = state as? Success
  when (overlay) {
    is AccountMenu ->
      AccountMenuSheet(
        account = overlay.account,
        groupName = loaded?.groups?.firstOrNull { it.id == overlay.account.group }?.name,
        onDismiss = onDismiss,
        onAction = onAction,
      ) { page, onBack, menu ->
        val id = overlay.account.id
        when (page) {
          Edit -> EditAccountSheet(id = id, onDismiss = onBack, whileLoading = menu)

          Close,
          Delete ->
            CloseAccountSheet(
              id = id,
              isDeleteOnly = page == Delete,
              onDismiss = onBack,
              onClose = onClose,
              onDelete = onDelete,
              whileLoading = menu,
            )
        }
      }

    CreateGroupDialog ->
      GroupNameDialog(
        title = Strings.commonNewGroup,
        initial = "",
        confirmText = Strings.commonCreate,
        isTaken = { name -> loaded?.isGroupNameTaken(name) == true },
        onDismiss = onDismiss,
        onConfirm = { name -> onAction(CreateGroup(name)) },
      )

    is RenameGroupDialog ->
      GroupNameDialog(
        title = Strings.commonRenameGroup,
        initial = overlay.group.name,
        confirmText = Strings.commonSave,
        isTaken = { name -> loaded?.isGroupNameTaken(name, except = overlay.group.id) == true },
        onDismiss = onDismiss,
        onConfirm = { name -> onAction(RenameGroup(overlay.group.id, name)) },
      )

    is DeleteGroupDialog ->
      DeleteGroupConfirmDialog(
        group = overlay.group,
        accountCount = overlay.accountCount,
        onDismiss = onDismiss,
        onConfirm = { onAction(DeleteGroup(overlay.group.id)) },
      )
  }
}

// Pages get the menu to show until they've loaded
@Composable
internal fun AccountMenuSheet(
  account: ManagedAccount,
  groupName: String?,
  onDismiss: () -> Unit,
  onAction: OnAction<ManageAccountsAction>,
  pageContent: @Composable (AccountPage, onBack: () -> Unit, menu: @Composable () -> Unit) -> Unit,
) {
  var page by remember { mutableStateOf<AccountPage?>(null) }

  SheetHost(onDismiss = onDismiss) { host ->
    val latestMenu by
      rememberUpdatedState<@Composable () -> Unit> {
        AccountMenuPage(
          account = account,
          groupName = groupName,
          onDismiss = host.dismiss,
          onOpen = { page = it },
          onAction = onAction,
        )
      }
    // Movable so it stays the same page when a loading page takes over showing it
    val menu = remember { movableContentOf { latestMenu() } }

    val current = page
    if (current == null) {
      menu()
    } else {
      pageContent(current, { page = null }, menu)
    }
  }
}

@Composable
private fun AccountMenuPage(
  account: ManagedAccount,
  groupName: String?,
  onDismiss: () -> Unit,
  onOpen: (AccountPage) -> Unit,
  onAction: OnAction<ManageAccountsAction>,
) =
  HostedSheet(onDismiss = onDismiss) {
    Column(modifier = Modifier.fillMaxWidth().padding(bottom = Dimens.Huge)) {
      Row(
        modifier =
          Modifier.fillMaxWidth().padding(horizontal = Dimens.Huge, vertical = Dimens.Large),
        verticalAlignment = CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.VeryLarge),
      ) {
        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(Dimens.Small),
        ) {
          Text(
            text = account.name,
            style = typography.headlineSmall,
            maxLines = 1,
            overflow = Ellipsis,
          )
          val budget =
            if (account.offBudget) {
              Strings.commonOffBudget
            } else {
              Strings.commonOnBudget
            }
          val count = account.transactionCount.toInt()
          val details =
            listOf(
              groupName ?: Strings.accountsManageUngrouped,
              budget,
              Plurals.accountsManageTransactionCount(count, count),
            )
          Text(
            text = details.joinToString(),
            style = typography.bodyMedium,
            color = colors.textTertiary,
          )
        }
        Text(
          text = account.balance.formattedText(),
          style = typography.titleMedium,
          color = if (account.balance < Zero) colors.numberNegative else colors.text,
        )
      }

      HorizontalDivider(modifier = Modifier.padding(vertical = Dimens.Large), color = colors.border)

      MenuItem(Strings.accountsManageMenuEdit, AktualIcons.Pencil1) { onOpen(Edit) }
      MenuItem(Strings.commonViewTransactions, MaterialIcons.ReceiptLong) {
        close { onAction(ViewTransactions(account.id)) }
      }
      MenuItem(Strings.commonCloseAccount, MaterialIcons.Archive) { onOpen(Close) }
      MenuItem(Strings.commonDeleteAccount, AktualIcons.Trash, color = colors.errorText) {
        onOpen(Delete)
      }
    }
  }

@Composable
private fun MenuItem(
  label: String,
  icon: ImageVector,
  color: Color = colors.text,
  onClick: () -> Unit,
) =
  BottomSheetListItem(
    label = label,
    labelColor = color,
    onClick = onClick,
    leadingContent = { Icon(imageVector = icon, contentDescription = null, tint = color) },
  )

@Composable
private fun GroupNameDialog(
  title: String,
  initial: String,
  confirmText: String,
  isTaken: (String) -> Boolean,
  onDismiss: () -> Unit,
  onConfirm: (String) -> Unit,
) {
  val nameState = rememberTextFieldState(initial)
  val name = nameState.text.toString().trim()
  val taken = name.isNotEmpty() && isTaken(name)
  val canConfirm = name.isNotEmpty() && !taken && name != initial
  AktualAlertDialog(
    title = title,
    onDismissRequest = onDismiss,
    buttons = {
      DialogTextButton(text = Strings.commonCancel, onClick = onDismiss)
      DialogTextButton(
        kind = Primary,
        text = confirmText,
        isEnabled = canConfirm,
        onClick = {
          onConfirm(name)
          onDismiss()
        },
      )
    },
  ) {
    FieldLabel(modifier = Modifier.fillMaxWidth(), text = Strings.commonName)
    AktualTextField(
      modifier = Modifier.fillMaxWidth(),
      state = nameState,
      singleLine = true,
      keyboardOptions = KeyboardOptions(capitalization = Sentences),
      placeholderText = Strings.accountsManageGroupNamePlaceholder,
      isError = taken,
      supportingText =
        if (taken) {
          { Text(Strings.accountsManageGroupNameDuplicate) }
        } else {
          null
        },
    )
  }
}

@Composable
private fun DeleteGroupConfirmDialog(
  group: AccountGroupItem,
  accountCount: Int,
  onDismiss: () -> Unit,
  onConfirm: () -> Unit,
) =
  AktualAlertDialog(
    title = Strings.commonDeleteTitle(group.name),
    highlight = colors.errorText,
    onDismissRequest = onDismiss,
    buttons = {
      DialogTextButton(text = Strings.commonCancel, onClick = onDismiss)
      DialogTextButton(
        kind = Destructive,
        text = Strings.commonDelete,
        onClick = {
          onConfirm()
          onDismiss()
        },
      )
    },
  ) {
    Text(
      if (accountCount == 0) {
        Strings.accountsManageGroupDeleteNone
      } else {
        Plurals.accountsManageGroupDeleteMessage(accountCount, accountCount)
      },
    )
  }

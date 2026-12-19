package aktual.budget.accounts.ui.manage

import aktual.budget.accounts.vm.manage.AccountGroupItem
import aktual.budget.accounts.vm.manage.ManagedAccount
import aktual.budget.model.AccountGroupId
import aktual.budget.model.AccountId
import androidx.compose.runtime.Immutable
import kotlin.jvm.JvmInline

internal sealed interface ManageAccountsAction

internal value object NavigateBack : ManageAccountsAction

internal value object Retry : ManageAccountsAction

internal value object ToggleClosed : ManageAccountsAction

internal value object NewAccount : ManageAccountsAction

@JvmInline internal value class Show(val overlay: ManageOverlay) : ManageAccountsAction

@JvmInline internal value class Reopen(val id: AccountId) : ManageAccountsAction

@JvmInline internal value class ViewTransactions(val id: AccountId) : ManageAccountsAction

@JvmInline internal value class CreateGroup(val name: String) : ManageAccountsAction

internal value class RenameGroup(val id: AccountGroupId, val name: String) : ManageAccountsAction

@JvmInline internal value class DeleteGroup(val id: AccountGroupId) : ManageAccountsAction

internal value class MoveAccount(
  val id: AccountId,
  val group: AccountGroupId?,
  val before: AccountId?,
) : ManageAccountsAction

internal value class MoveGroup(val id: AccountGroupId, val before: AccountGroupId?) :
  ManageAccountsAction

// The sheet or dialog shown over the list
@Immutable internal sealed interface ManageOverlay

@JvmInline internal value class AccountMenu(val account: ManagedAccount) : ManageOverlay

internal value object CreateGroupDialog : ManageOverlay

@JvmInline internal value class RenameGroupDialog(val group: AccountGroupItem) : ManageOverlay

internal value class DeleteGroupDialog(val group: AccountGroupItem, val accountCount: Int) :
  ManageOverlay

// The pages opened from the account menu, inside the same sheet
internal enum class AccountPage {
  Edit,
  Close,
  Delete,
}

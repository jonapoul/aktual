package aktual.budget.transactions.ui

import aktual.budget.model.AccountId
import aktual.budget.transactions.vm.AccountChoice
import aktual.budget.transactions.vm.LoadedAccount
import aktual.budget.transactions.vm.ReconcileStart
import aktual.core.icons.AktualIcons
import aktual.core.icons.CheckCircle1
import aktual.core.icons.DotsHorizontalTriple
import aktual.core.icons.Pencil1
import aktual.core.icons.Trash
import aktual.core.icons.Tuning
import aktual.core.icons.material.Archive
import aktual.core.icons.material.MaterialIcons
import aktual.core.icons.material.Undo
import aktual.core.l10n.Strings
import aktual.core.ui.AktualAlertDialog
import aktual.core.ui.AktualDropdownMenu
import aktual.core.ui.AktualDropdownMenuItem
import aktual.core.ui.AktualIconButton
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTopAppBar
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.DialogTextButton
import aktual.core.ui.HazedTopBarState
import aktual.core.ui.NavDrawerOrBackIconButton
import aktual.core.ui.OnAction
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.hazedTopBar
import aktual.core.ui.rememberHazedTopBarState
import aktual.core.ui.stringLong
import aktual.core.ui.topBarHazeOffset
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.datetime.YearMonth

@Composable
internal fun TransactionsTitleBar(
  hazeState: HazedTopBarState,
  listState: LazyListState,
  loadedAccount: LoadedAccount,
  onAction: OnAction<Action>,
  onOpenViewOptions: () -> Unit,
  reconcileStart: ReconcileStart? = null,
  accountChoices: ImmutableList<AccountChoice> = persistentListOf(),
) {
  val title = loadedAccount.title()

  AktualTopAppBar(
    modifier =
      Modifier.hazedTopBar(
        state = hazeState,
        scrollOffset = { listState.topBarHazeOffset() },
        // The list leaves space for the bar in its first item instead of its padding
        movesWithBar = { !hazeState.enabled || listState.firstVisibleItemIndex == 0 },
        scrollable = { listState },
      ),
    scrollBehavior = hazeState.scrollBehavior,
    navigationIcon = { NavDrawerOrBackIconButton() },
    title = {
      if (
        (loadedAccount is SpecificAccount || loadedAccount == AllAccounts) &&
          accountChoices.isNotEmpty()
      ) {
        AccountSwitcher(
          title = title,
          selected = (loadedAccount as? SpecificAccount)?.account?.id,
          choices = accountChoices,
          onAction = onAction,
        )
      } else {
        Text(text = title, maxLines = 1, overflow = Ellipsis)
      }
    },
    actions = {
      TransactionsActions(
        loadedAccount = loadedAccount,
        reconcileStart = reconcileStart,
        onOpenViewOptions = onOpenViewOptions,
        onAction = onAction,
      )
    },
  )
}

@Composable
private fun LoadedAccount.title(): String =
  when (this) {
    AllAccounts -> Strings.transactionsTitleAll
    Uncategorised -> Strings.commonUncategorized
    Loading -> Strings.commonLoading
    is SpecificAccount -> account.name ?: Strings.transactionsTitleNone
    is Group ->
      when (group) {
        OnBudget -> Strings.transactionsTitleOnBudget
        OffBudget -> Strings.transactionsTitleOffBudget
        Closed -> Strings.transactionsTitleClosed
      }
    is SpecificTag -> "#$tag"
    is Filtered -> title
    is SpecificCategory ->
      month?.let {
        Strings.transactionsCategoryTitle(name, it.stringLong())
      } ?: name
  }

@Composable
private fun TransactionsActions(
  loadedAccount: LoadedAccount,
  reconcileStart: ReconcileStart?,
  onOpenViewOptions: () -> Unit,
  onAction: OnAction<Action>,
) {
  AktualIconButton(
    imageVector = AktualIcons.Tuning,
    contentDescription = Strings.commonViewOptions,
    onClick = onOpenViewOptions,
  )

  if (loadedAccount is SpecificAccount) {
    TransactionsMenu(
      accountId = loadedAccount.account.id,
      isClosed = loadedAccount.account.closed == true,
      reconcileStart = reconcileStart,
      onAction = onAction,
    )
  }
}

@Composable
private fun TransactionsMenu(
  accountId: AccountId,
  isClosed: Boolean,
  reconcileStart: ReconcileStart?,
  onAction: OnAction<Action>,
  modifier: Modifier = Modifier,
) {
  var expanded by remember { mutableStateOf(false) }
  var showReconcile by remember { mutableStateOf(false) }
  var confirmDelete by remember { mutableStateOf(false) }

  Box(modifier = modifier) {
    AktualIconButton(
      imageVector = AktualIcons.DotsHorizontalTriple,
      contentDescription = Strings.commonMenu,
      onClick = { expanded = true },
    )

    AktualDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
      if (reconcileStart != null) {
        AktualDropdownMenuItem(
          text = Strings.transactionsReconcile,
          leadingIcon = AktualIcons.CheckCircle1,
          onClick = {
            expanded = false
            showReconcile = true
          },
        )
      }
      AktualDropdownMenuItem(
        text = Strings.commonEditAccount,
        leadingIcon = AktualIcons.Pencil1,
        onClick = {
          expanded = false
          onAction(Action.EditAccount(accountId))
        },
      )
      if (isClosed) {
        AktualDropdownMenuItem(
          text = Strings.transactionsReopenAccount,
          leadingIcon = MaterialIcons.Undo,
          onClick = {
            expanded = false
            onAction(ReopenAccount)
          },
        )
        AktualDropdownMenuItem(
          text = Strings.commonDeleteAccount,
          leadingIcon = AktualIcons.Trash,
          color = colors.errorText,
          onClick = {
            expanded = false
            confirmDelete = true
          },
        )
      } else {
        // Its sheet offers deleting instead
        AktualDropdownMenuItem(
          text = Strings.commonCloseAccount,
          leadingIcon = MaterialIcons.Archive,
          onClick = {
            expanded = false
            onAction(Action.CloseAccount(accountId))
          },
        )
      }
    }
  }

  if (showReconcile && reconcileStart != null) {
    ReconcileSheet(
      start = reconcileStart,
      onConfirm = { target ->
        showReconcile = false
        onAction(Action.StartReconciling(target))
      },
      onDismiss = { showReconcile = false },
    )
  }

  if (confirmDelete) {
    ConfirmDeleteAccountDialog(
      onConfirm = {
        confirmDelete = false
        onAction(DeleteAccount)
      },
      onCancel = { confirmDelete = false },
    )
  }
}

@Composable
private fun ConfirmDeleteAccountDialog(onConfirm: () -> Unit, onCancel: () -> Unit) =
  AktualAlertDialog(
    title = Strings.transactionsDeleteAccountTitle,
    highlight = colors.errorText,
    onDismissRequest = onCancel,
    buttons = {
      DialogTextButton(text = Strings.commonCancel, onClick = onCancel)
      DialogTextButton(
        kind = Destructive,
        text = Strings.commonDelete,
        onClick = onConfirm,
      )
    },
    content = { Text(Strings.transactionsDeleteAccountMessage) },
  )

@Preview
@Composable
private fun PreviewTransactionsTitleBar(
  @PreviewParameter(TransactionsTitleBarProvider::class) params: ColorParams<LoadedAccount>,
) =
  PreviewWithColorParams(params) {
    TransactionsTitleBar(
      hazeState = rememberHazedTopBarState(),
      listState = rememberLazyListState(),
      loadedAccount = this,
      onAction = {},
      onOpenViewOptions = {},
    )
  }

private class TransactionsTitleBarProvider :
  ColorParamsProvider<LoadedAccount>(
    "All accounts" to AllAccounts,
    "Uncategorised" to Uncategorised,
    "Loading" to Loading,
    "Account" to LoadedAccount.SpecificAccount(PREVIEW_ACCOUNT),
    "Closed account" to LoadedAccount.SpecificAccount(PREVIEW_ACCOUNT.copy(closed = true)),
    "Group" to LoadedAccount.Group(OnBudget),
    "Tag" to LoadedAccount.SpecificTag("groceries"),
    "Category" to LoadedAccount.SpecificCategory("Groceries", PREVIEW_MONTH),
    "Filtered" to LoadedAccount.Filtered("Groceries, Mar 26"),
  )

private val PREVIEW_MONTH = YearMonth(2026, 10)

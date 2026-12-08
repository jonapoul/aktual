package aktual.budget.accounts.ui

import aktual.budget.accounts.components.AccountGroupPicker
import aktual.budget.accounts.vm.CreateAccountState
import aktual.budget.accounts.vm.CreateAccountViewModel
import aktual.budget.accounts.vm.manage.AccountGroupItem
import aktual.budget.model.AccountGroupId
import aktual.budget.model.AccountId
import aktual.core.l10n.Strings
import aktual.core.nav.BackNavigator
import aktual.core.ui.AktualAlertDialog
import aktual.core.ui.AktualButton
import aktual.core.ui.AktualTextField
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.BackHandler
import aktual.core.ui.BottomSpacing
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.DialogTextButton
import aktual.core.ui.DockedKeypad
import aktual.core.ui.KeypadAmount
import aktual.core.ui.NavBackIconButton
import aktual.core.ui.OnAction
import aktual.core.ui.PageBackground
import aktual.core.ui.PortraitPreview
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.hazedTopBar
import aktual.core.ui.hazedTopBarContent
import aktual.core.ui.hazedTopBarContentPadding
import aktual.core.ui.rememberHazedTopBarState
import aktual.core.ui.switch
import aktual.core.ui.toggleSign
import aktual.core.ui.transparentTopAppBarColors
import aktual.core.ui.verticalScrollWithBar
import androidx.compose.animation.CapturedAnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment.Companion.BottomCenter
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Alignment.Companion.Top
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.collections.immutable.persistentListOf

@Composable
fun CreateAccountScreen(
  back: BackNavigator,
  toAccount: (AccountId) -> Unit,
  modifier: Modifier = Modifier,
  viewModel: CreateAccountViewModel = metroViewModel(),
) {
  val state by viewModel.state.collectAsStateWithLifecycle()
  val currentToAccount by rememberUpdatedState(toAccount)

  LaunchedEffect(viewModel) {
    viewModel.events.collect { event ->
      when (event) {
        is Created -> currentToAccount(event.id)
      }
    }
  }

  CreateAccountScaffold(
    modifier = modifier,
    state = state,
    onAction = { action ->
      when (action) {
        NavigateBack -> back()
        Create -> viewModel.create()
        DismissSaveError -> viewModel.dismissSaveError()
        is SetName -> viewModel.setName(action.name)
        is SetBalance -> viewModel.setBalance(action.balance)
        is SetOffBudget -> viewModel.setOffBudget(action.offBudget)
        is SetGroup -> viewModel.setGroup(action.group)
      }
    },
  )
}

@Composable
private fun CreateAccountScaffold(
  state: CreateAccountState,
  onAction: OnAction<CreateAccountAction>,
  modifier: Modifier = Modifier,
) {
  val nameState = rememberTextFieldState()
  val balanceState = rememberTextFieldState()
  var isTypingBalance by remember { mutableStateOf(false) }
  var keypadHeight by remember { mutableStateOf(0.dp) }
  BackHandler(enabled = isTypingBalance) { isTypingBalance = false }

  LaunchedEffect(Unit) {
    snapshotFlow { nameState.text.toString() }.collect { onAction(SetName(it)) }
  }
  LaunchedEffect(Unit) {
    snapshotFlow { balanceState.text.toString() }.collect { onAction(SetBalance(it)) }
  }

  val hazeState = rememberHazedTopBarState()
  val scrollState = rememberScrollState()

  Scaffold(
    modifier = modifier.fillMaxSize().imePadding(),
    topBar = {
      TopAppBar(
        modifier = Modifier.hazedTopBar(hazeState, scrollState),
        colors = colors.transparentTopAppBarColors(),
        navigationIcon = { NavBackIconButton(onClick = { onAction(NavigateBack) }) },
        title = { Text(Strings.accountsCreateTitle) },
      )
    },
  ) { innerPadding ->
    Box(modifier = Modifier.fillMaxSize()) {
      PageBackground()

      Column(
        modifier =
          Modifier.hazedTopBarContent(hazeState, innerPadding)
            .fillMaxSize()
            .verticalScrollWithBar(scrollState, hazedTopBarContentPadding(hazeState, innerPadding))
            .padding(hazedTopBarContentPadding(hazeState, innerPadding))
            .padding(CreateAccountDS.contentPadding),
        verticalArrangement = Arrangement.spacedBy(CreateAccountDS.fieldSpacing),
      ) {
        CreateAccountForm(
          state = state,
          nameState = nameState,
          balanceState = balanceState,
          isTypingBalance = isTypingBalance,
          onTypeBalance = { isTypingBalance = it },
          onAction = onAction,
        )
        // Leaves room to scroll the form clear of the keypad
        if (isTypingBalance) Spacer(Modifier.height(keypadHeight)) else BottomSpacing()
      }

      DockedKeypad(
        modifier = Modifier.align(BottomCenter),
        isVisible = isTypingBalance,
        state = balanceState,
        canFinish = state.isBalanceValid,
        onDone = { isTypingBalance = false },
        onToggleSign = balanceState::toggleSign,
        onHeightChange = { keypadHeight = it },
      )

      state.saveError?.let { message ->
        AktualAlertDialog(
          title = Strings.accountsCreateFailureTitle,
          highlight = colors.errorText,
          onDismissRequest = { onAction(DismissSaveError) },
          buttons = {
            DialogTextButton(
              text = Strings.commonOk,
              onClick = { onAction(DismissSaveError) },
            )
          },
          content = { Text(message) },
        )
      }
    }
  }
}

@Suppress("UnusedReceiverParameter")
@Composable
private fun ColumnScope.CreateAccountForm(
  state: CreateAccountState,
  nameState: TextFieldState,
  balanceState: TextFieldState,
  isTypingBalance: Boolean,
  onTypeBalance: (Boolean) -> Unit,
  onAction: OnAction<CreateAccountAction>,
) {
  Column(verticalArrangement = Arrangement.spacedBy(CreateAccountDS.labelSpacing)) {
    Text(
      text = Strings.commonName,
      style = typography.bodyLarge,
    )
    AktualTextField(
      // The keypad would cover the system keyboard
      modifier = Modifier.fillMaxWidth().onFocusChanged { if (it.isFocused) onTypeBalance(false) },
      state = nameState,
      singleLine = true,
      placeholderText = Strings.accountsCreateNamePlaceholder,
      keyboardOptions = KeyboardOptions(capitalization = Words),
      supportingText =
        state.duplicateName?.let { name ->
          { Text(text = Strings.accountsCreateNameDuplicate(name), color = colors.errorText) }
        },
    )
  }

  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(CreateAccountDS.fieldSpacing),
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = Strings.commonOffBudget,
        style = typography.bodyLarge,
      )
      Text(
        text = Strings.accountsCreateOffBudgetHint,
        style = typography.bodySmall,
        color = colors.textTertiary,
      )
    }
    Switch(
      checked = state.offBudget,
      onCheckedChange = { onAction(SetOffBudget(it)) },
      colors = colors.switch(),
    )
  }

  // Nothing to pick until a group exists
  if (state.groups.isNotEmpty()) {
    Column(verticalArrangement = Arrangement.spacedBy(CreateAccountDS.labelSpacing)) {
      Text(
        text = Strings.commonGroup,
        style = typography.bodyLarge,
      )
      AccountGroupPicker(
        value = state.group,
        groups = state.groups,
        onValueChange = { onAction(SetGroup(it)) },
      )
    }
  }

  Column(verticalArrangement = Arrangement.spacedBy(CreateAccountDS.labelSpacing)) {
    Text(
      text = Strings.commonStartingBalance,
      style = typography.bodyLarge,
    )
    KeypadAmount(
      modifier = Modifier.fillMaxWidth(),
      state = balanceState,
      isActive = isTypingBalance,
      onClick = { onTypeBalance(true) },
    )
    CapturedAnimatedVisibility(
      visible = !state.isBalanceValid,
      enter = fadeIn() + expandVertically(expandFrom = Top),
      exit = fadeOut() + shrinkVertically(shrinkTowards = Top),
    ) {
      Text(
        text = Strings.accountsCreateBalanceInvalid,
        style = typography.bodySmall,
        color = colors.errorText,
      )
    }
  }

  AktualButton(
    kind = Primary,
    modifier = Modifier.fillMaxWidth(),
    text = Strings.commonCreate,
    isEnabled = state.canCreate,
    isLoading = state.isSaving,
    onClick = { onAction(Create) },
  )
}

private object CreateAccountDS {
  val contentPadding = 16.dp
  val fieldSpacing = 16.dp
  val labelSpacing = 4.dp
}

@PortraitPreview
@Composable
private fun PreviewCreateAccountScreen(
  @PreviewParameter(CreateAccountStateProvider::class) params: ColorParams<CreateAccountState>,
) = PreviewWithColorParams(params) { CreateAccountScaffold(state = this, onAction = {}) }

private class CreateAccountStateProvider :
  ColorParamsProvider<CreateAccountState>(
    CreateAccountState(),
    CreateAccountState(
      offBudget = true,
      canCreate = true,
      group = AccountGroupId("savings"),
      groups =
        persistentListOf(
          AccountGroupItem(AccountGroupId("everyday"), "Everyday"),
          AccountGroupItem(AccountGroupId("savings"), "Savings"),
        ),
    ),
    CreateAccountState(duplicateName = "Savings", isBalanceValid = false),
    CreateAccountState(canCreate = true, isSaving = true),
  )

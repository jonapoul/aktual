package aktual.budget.list.ui

import aktual.budget.list.vm.BudgetNameError
import aktual.budget.list.vm.CreateBudgetState
import aktual.budget.list.vm.CreateBudgetViewModel
import aktual.budget.list.vm.MAX_BUDGET_NAME_LENGTH
import aktual.budget.list.vm.NewBudgetForm
import aktual.budget.list.vm.uniqueBudgetName
import aktual.budget.list.vm.validateBudgetName
import aktual.budget.model.Amount
import aktual.budget.model.BudgetType
import aktual.budget.model.CurrencyConfig
import aktual.budget.model.DateFormat
import aktual.budget.model.FirstDayOfWeek
import aktual.budget.model.NumberFormat
import aktual.budget.model.NumberFormatConfig
import aktual.budget.utils.UploadResult
import aktual.core.icons.Add
import aktual.core.icons.AktualIcons
import aktual.core.l10n.Strings
import aktual.core.nav.BackNavigator
import aktual.core.nav.BudgetNavRailNavigator
import aktual.core.ui.AktualAlertDialog
import aktual.core.ui.AktualFab
import aktual.core.ui.AktualTextField
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.AktualTopAppBar
import aktual.core.ui.BackHandler
import aktual.core.ui.BottomSpacing
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.CornerFabs
import aktual.core.ui.DialogTextButton
import aktual.core.ui.Dimens
import aktual.core.ui.ErrorBanner
import aktual.core.ui.FabClearance
import aktual.core.ui.NavBackIconButton
import aktual.core.ui.OnAction
import aktual.core.ui.PageBackground
import aktual.core.ui.PortraitPreview
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.RadioOptionRow
import aktual.core.ui.VerticalSpacer
import aktual.core.ui.hazedTopBar
import aktual.core.ui.hazedTopBarContent
import aktual.core.ui.hazedTopBarContentPadding
import aktual.core.ui.isScrollingUp
import aktual.core.ui.limitContentWidth
import aktual.core.ui.rememberHazedTopBarState
import aktual.core.ui.verticalScrollWithBar
import aktual.prefs.components.BooleanPreferenceItem
import aktual.prefs.components.ListPreferenceItem
import aktual.prefs.components.PreferenceGroup
import aktual.prefs.components.label
import androidx.compose.foundation.layout.Arrangement.spacedBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList

@Composable
internal fun CreateBudgetScreen(
  back: BackNavigator,
  toBudget: BudgetNavRailNavigator,
  modifier: Modifier = Modifier,
  viewModel: CreateBudgetViewModel = metroViewModel(),
) {
  val form by viewModel.form.collectAsStateWithLifecycle()
  val state by viewModel.state.collectAsStateWithLifecycle()
  val existingNames by viewModel.existingNames.collectAsStateWithLifecycle()

  LaunchedEffect(viewModel) { viewModel.created.collect { toBudget() } }

  // Leaving would cancel it halfway, with files already written
  val isCreating = state is Creating
  BackHandler(enabled = isCreating) {}

  val nameState = rememberTextFieldState()
  existingNames?.let { names -> SuggestName(nameState, names) }

  CreateBudgetScaffold(
    modifier = modifier,
    form = form,
    state = state,
    nameState = nameState,
    existingNames = existingNames ?: persistentSetOf(),
    onAction = { action ->
      when (action) {
        NavigateBack -> if (!isCreating) back()
        Create -> viewModel.create(nameState.text.toString())
        OpenCreated -> viewModel.openCreatedBudget()
        is SetForm -> viewModel.setForm(action.form)
      }
    },
  )
}

// Fills in a name no other budget has, unless the user has already changed it
@Composable
private fun SuggestName(nameState: TextFieldState, existingNames: ImmutableSet<String>) {
  val suggestion = uniqueBudgetName(Strings.budgetCreateDefaultName, existingNames)
  var previous by rememberSaveable { mutableStateOf("") }
  SideEffect(suggestion) {
    if (nameState.text.toString() == previous) nameState.setTextAndPlaceCursorAtEnd(suggestion)
    previous = suggestion
  }
}

@Composable
private fun CreateBudgetScaffold(
  form: NewBudgetForm,
  state: CreateBudgetState,
  nameState: TextFieldState,
  existingNames: ImmutableSet<String>,
  onAction: OnAction<CreateBudgetAction>,
  modifier: Modifier = Modifier,
) {
  val hazeState = rememberHazedTopBarState()
  val scrollState = rememberScrollState()
  val nameError = validateBudgetName(nameState.text.toString(), existingNames)
  val isCreating = state is Creating
  val canCreate = nameError == null && !isCreating

  // The error is shown at the top
  LaunchedEffect(state) { if (state is Failed) scrollState.animateScrollTo(0) }

  Scaffold(
    modifier = modifier.fillMaxSize().imePadding(),
    topBar = {
      AktualTopAppBar(
        modifier = Modifier.hazedTopBar(hazeState, scrollState),
        scrollBehavior = hazeState.scrollBehavior,
        navigationIcon = { NavBackIconButton(onClick = { onAction(NavigateBack) }) },
        title = { Text(Strings.budgetCreateTitle) },
      )
    },
  ) { innerPadding ->
    Box(modifier = Modifier.fillMaxSize()) {
      PageBackground()

      val contentPadding = hazedTopBarContentPadding(hazeState, innerPadding)
      Column(
        modifier =
          Modifier.hazedTopBarContent(hazeState, innerPadding)
            .fillMaxSize()
            .verticalScrollWithBar(scrollState, contentPadding)
            .padding(contentPadding)
            .limitContentWidth()
            .padding(Dimens.Huge),
        verticalArrangement = spacedBy(Dimens.Huge),
      ) {
        CreateBudgetForm(form, state, nameState, nameError, canCreate, onAction)
        VerticalSpacer(FabClearance)
        BottomSpacing()
      }

      CornerFabs(
        end = {
          AktualFab(
            text = Strings.commonCreate,
            icon = AktualIcons.Add,
            isExpanded = scrollState.isScrollingUp(),
            isEnabled = canCreate,
            isLoading = isCreating,
            onClick = { onAction(Create) },
          )
        },
      )
    }
  }

  if (state is UploadFailed) {
    UploadFailedDialog(failure = state.failure, onOpen = { onAction(OpenCreated) })
  }
}

@Composable
private fun ColumnScope.CreateBudgetForm(
  form: NewBudgetForm,
  state: CreateBudgetState,
  nameState: TextFieldState,
  nameError: BudgetNameError?,
  canCreate: Boolean,
  onAction: OnAction<CreateBudgetAction>,
) {
  val onChange = { changed: NewBudgetForm -> onAction(CreateBudgetAction.SetForm(changed)) }
  if (state is Failed) {
    ErrorBanner(modifier = Modifier.fillMaxWidth(), text = Strings.budgetCreateErrorFailed)
  }

  NameField(
    nameState = nameState,
    // The new budget's own name can show up as taken before it opens
    error = nameError.takeUnless { state is Creating || state is UploadFailed },
    onDone = { if (canCreate) onAction(Create) },
  )
  BudgetTypeGroup(form.budgetType, onSelect = { onChange(form.copy(budgetType = it)) })
  FormattingGroup(form, onChange)
  PreferenceGroup(title = Strings.sync) {
    BooleanPreferenceItem(
      value = form.syncWithServer,
      onValueChange = { onChange(form.copy(syncWithServer = it)) },
      title = Strings.budgetCreateSync,
      subtitle = Strings.budgetCreateSyncHint,
      icon = null,
    )
  }
}

@Composable
private fun NameField(nameState: TextFieldState, error: BudgetNameError?, onDone: () -> Unit) {
  // Blank already disables the create button, so don't nag about it
  val message = if (error == null || error == Blank) null else error.message()
  PreferenceGroup(title = Strings.commonBudgetName) {
    AktualTextField(
      modifier = Modifier.fillMaxWidth().padding(Dimens.Large),
      state = nameState,
      placeholderText = Strings.commonBudgetName,
      singleLine = true,
      keyboardOptions = KeyboardOptions(capitalization = Sentences, imeAction = Done),
      onKeyboardAction = { onDone() },
      supportingText = message?.let { { Text(text = it, color = colors.errorText) } },
    )
  }
}

@Composable
private fun BudgetTypeGroup(selected: BudgetType, onSelect: (BudgetType) -> Unit) =
  PreferenceGroup(title = Strings.budgetCreateType) {
    Column(modifier = Modifier.fillMaxWidth().selectableGroup()) {
      BudgetType.entries.forEach { type ->
        RadioOptionRow(isSelected = type == selected, onClick = { onSelect(type) }) {
          Column(modifier = Modifier.weight(1f), verticalArrangement = spacedBy(Dimens.Small)) {
            Text(type.title())
            Text(text = type.hint(), style = typography.bodySmall, color = colors.textTertiary)
          }
        }
      }
    }
  }

@Composable
private fun BudgetType.title(): String =
  when (this) {
    Envelope -> Strings.budgetCreateTypeEnvelope
    Tracking -> Strings.budgetCreateTypeTracking
  }

@Composable
private fun BudgetType.hint(): String =
  when (this) {
    Envelope -> Strings.budgetCreateTypeEnvelopeHint
    Tracking -> Strings.budgetCreateTypeTrackingHint
  }

@Composable
private fun FormattingGroup(form: NewBudgetForm, onChange: (NewBudgetForm) -> Unit) =
  PreferenceGroup(
    title = Strings.budgetCreateFormatting,
    subtitle = Strings.budgetCreateFormattingHint,
  ) {
    ListPreferenceItem(
      value = form.numberFormat,
      options = NumberFormats,
      optionString = { it.example(form.hideFraction) },
      optionSuffix = null,
      onValueChange = { onChange(form.copy(numberFormat = it)) },
      title = Strings.settingsFormatNumbers,
      subtitle = null,
      icon = null,
    )
    BooleanPreferenceItem(
      value = form.hideFraction,
      onValueChange = { onChange(form.copy(hideFraction = it)) },
      title = Strings.settingsFormatDecimal,
      subtitle = null,
      icon = null,
    )
    ListPreferenceItem(
      value = form.dateFormat,
      options = DateFormats,
      optionString = { it.label() },
      optionSuffix = null,
      onValueChange = { onChange(form.copy(dateFormat = it)) },
      title = Strings.settingsFormatDates,
      subtitle = null,
      icon = null,
    )
    ListPreferenceItem(
      value = form.firstDayOfWeek,
      options = DaysOfWeek,
      optionString = { it.label() },
      optionSuffix = null,
      onValueChange = { onChange(form.copy(firstDayOfWeek = it)) },
      title = Strings.settingsFormatFirstDay,
      subtitle = null,
      icon = null,
    )
  }

private fun NumberFormat.example(hideFraction: Boolean): String =
  ExampleAmount.toString(
    numberFormatConfig = NumberFormatConfig(this, hideFraction),
    currencyConfig = CurrencyConfig(None, position = BeforeAmount, includeSpace = false),
    includeSign = false,
    isPrivacyEnabled = false,
  )

private val ExampleAmount = Amount(1_234_567.89)
private val NumberFormats = NumberFormat.entries.toImmutableList()
private val DateFormats = DateFormat.entries.toImmutableList()
private val DaysOfWeek = FirstDayOfWeek.entries.toImmutableList()

@Composable
private fun BudgetNameError.message(): String =
  when (this) {
    Blank -> Strings.budgetCreateErrorBlank
    TooLong -> Strings.budgetCreateErrorTooLong(MAX_BUDGET_NAME_LENGTH)
    is Taken -> Strings.budgetCreateErrorTaken(name)
  }

@Composable
private fun UploadFailedDialog(failure: UploadResult.Failure, onOpen: () -> Unit) =
  AktualAlertDialog(
    title = Strings.commonCreateBudget,
    onDismissRequest = onOpen,
    buttons = {
      DialogTextButton(kind = Primary, text = Strings.budgetCreateOpen, onClick = onOpen)
    },
    content = {
      Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = spacedBy(Dimens.Large)) {
        Text(
          text = Strings.budgetCreateUploadFailed,
          style = typography.bodyMedium,
          color = colors.text,
        )
        Text(text = failure.message(), style = typography.bodyMedium, color = colors.errorText)
      }
    },
  )

@Composable
private fun UploadResult.Failure.message(): String =
  when (this) {
    LocalOnly -> Strings.budgetUploadErrorLocalOnly
    NoServer -> Strings.budgetUploadErrorNoServer
    MissingKey -> Strings.budgetUploadErrorMissingKey
    EncryptFailed -> Strings.budgetUploadErrorEncryptFailed
    is Rejected -> Strings.budgetUploadErrorRejected(reason)
    Unreachable -> Strings.budgetUploadErrorUnreachable
  }

@PortraitPreview
@Composable
private fun PreviewCreateBudgetScaffold(
  @PreviewParameter(CreateBudgetProvider::class) params: ColorParams<PreviewParams>,
) =
  PreviewWithColorParams(params) {
    CreateBudgetScaffold(
      form = params.data.form,
      state = params.data.state,
      nameState = rememberTextFieldState(params.data.name),
      existingNames = persistentSetOf("My Finances"),
      onAction = {},
    )
  }

private data class PreviewParams(
  val name: String,
  val state: CreateBudgetState = Idle,
  val form: NewBudgetForm = NewBudgetForm(),
)

private class CreateBudgetProvider :
  ColorParamsProvider<PreviewParams>(
    "Idle" to PreviewParams("My Finances 1"),
    "On this device" to
      PreviewParams(
        name = "Household",
        form = NewBudgetForm(budgetType = Tracking, syncWithServer = false),
      ),
    "Name taken" to PreviewParams("My Finances"),
    "Creating" to PreviewParams("Household", Creating),
    "Failed" to PreviewParams("Household", Failed),
  )

@Preview
@Composable
private fun PreviewUploadFailedDialog(
  @PreviewParameter(UploadFailedDialogProvider::class) params: ColorParams<UploadResult.Failure>,
) = PreviewWithColorParams(params) { UploadFailedDialog(failure = params.data, onOpen = {}) }

private class UploadFailedDialogProvider :
  ColorParamsProvider<UploadResult.Failure>(
    "Rejected" to UploadResult.Rejected("file-has-new-key"),
    "Unreachable" to UploadResult.Unreachable,
  )

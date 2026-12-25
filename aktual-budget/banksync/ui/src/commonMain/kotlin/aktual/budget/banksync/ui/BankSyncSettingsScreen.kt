package aktual.budget.banksync.ui

import aktual.budget.banksync.domain.MappedField
import aktual.budget.banksync.domain.TransactionDirection
import aktual.budget.banksync.vm.settings.BankSyncSettingsState
import aktual.budget.banksync.vm.settings.BankSyncSettingsViewModel
import aktual.budget.banksync.vm.settings.FieldOption
import aktual.budget.banksync.vm.settings.MappedFieldRow
import aktual.budget.model.AccountId
import aktual.core.icons.AktualIcons
import aktual.core.icons.Calendar3
import aktual.core.icons.CheveronLeft
import aktual.core.icons.Pencil1
import aktual.core.icons.Refresh
import aktual.core.icons.Reports
import aktual.core.icons.material.Badge
import aktual.core.icons.material.MaterialIcons
import aktual.core.icons.material.Timer
import aktual.core.l10n.Strings
import aktual.core.nav.BackNavigator
import aktual.core.ui.AktualAlertDialog
import aktual.core.ui.AktualButton
import aktual.core.ui.AktualExposedDropDownMenu
import aktual.core.ui.AktualSlidingToggleButton
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.AktualTopAppBar
import aktual.core.ui.BackHandler
import aktual.core.ui.BackOrDiscardButton
import aktual.core.ui.BottomSpacing
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.DialogTextButton
import aktual.core.ui.Dimens
import aktual.core.ui.DiscardChangesDialog
import aktual.core.ui.EditFabs
import aktual.core.ui.FabClearance
import aktual.core.ui.FailureAction
import aktual.core.ui.FailureScreen
import aktual.core.ui.LocalSnackbars
import aktual.core.ui.OnAction
import aktual.core.ui.PageBackground
import aktual.core.ui.PortraitPreview
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.RounderCardShape
import aktual.core.ui.ShimmerBlock
import aktual.core.ui.ShimmerLine
import aktual.core.ui.hazedTopBar
import aktual.core.ui.hazedTopBarContent
import aktual.core.ui.hazedTopBarContentPadding
import aktual.core.ui.isScrollingUp
import aktual.core.ui.limitContentWidth
import aktual.core.ui.rememberHazedTopBarState
import aktual.core.ui.verticalScrollWithBar
import aktual.prefs.components.BasicPreferenceItem
import aktual.prefs.components.BooleanPreferenceItem
import aktual.prefs.components.PreferenceGroup
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment.Companion.BottomCenter
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEach
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.valentinilk.shimmer.rememberShimmer
import com.valentinilk.shimmer.shimmer
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

@Composable
internal fun BankSyncSettingsScreen(
  id: AccountId,
  back: BackNavigator,
  modifier: Modifier = Modifier,
  viewModel: BankSyncSettingsViewModel = bankSyncSettingsViewModel(id),
) {
  val state by viewModel.state.collectAsStateWithLifecycle()
  val snackbars = LocalSnackbars.current

  LaunchedEffect(viewModel) {
    viewModel.events.collect { event ->
      when (event) {
        Saved -> back()
        is SaveFailed -> snackbars.show { showSettingsSaveFailed(event.cause) }
        Unlinked -> back()
        is UnlinkFailed -> snackbars.show { showUnlinkFailed(event.cause) }
      }
    }
  }

  BankSyncSettingsScaffold(
    modifier = modifier,
    state = state,
    onAction = { action ->
      when (action) {
        NavigateBack -> back()
        SaveSettings -> viewModel.save()
        RevertSettings -> viewModel.revert()
        UnlinkAccount -> viewModel.unlink()
        is SetToggle -> viewModel.set(action.toggle, action.value)
        is SetDirection -> viewModel.setDirection(action.direction)
        is SetMapping -> viewModel.setMapping(action.field, action.value)
      }
    },
  )
}

@Composable
private fun bankSyncSettingsViewModel(id: AccountId) =
  assistedMetroViewModel<BankSyncSettingsViewModel, BankSyncSettingsViewModel.Factory>(
    key = id.value,
  ) {
    create(id)
  }

@Composable
internal fun BankSyncSettingsScaffold(
  state: BankSyncSettingsState,
  onAction: OnAction<BankSyncSettingsAction>,
  modifier: Modifier = Modifier,
) {
  val hazeState = rememberHazedTopBarState()
  val scrollState = rememberScrollState()
  val hasChanges = state is Editing && state.hasChanges
  var showDiscardDialog by remember { mutableStateOf(false) }
  BackHandler(enabled = hasChanges) { showDiscardDialog = true }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    topBar = {
      AktualTopAppBar(
        modifier = Modifier.hazedTopBar(hazeState, scrollState),
        scrollBehavior = hazeState.scrollBehavior,
        navigationIcon = {
          BackOrDiscardButton(
            hasChanges = hasChanges,
            discardText = Strings.commonDiscard,
            onBack = { onAction(NavigateBack) },
            onDiscard = { showDiscardDialog = true },
          )
        },
        title = {
          Column {
            Text(text = Strings.bankSyncSettingsTitle)
            if (state is Editing) {
              Text(
                text = state.accountName ?: Strings.bankSyncUnnamedAccount,
                style = typography.bodySmall,
                color = colors.textTertiary,
                maxLines = 1,
                overflow = Ellipsis,
              )
            }
          }
        },
      )
    },
  ) { innerPadding ->
    Box(modifier = Modifier.fillMaxSize()) {
      PageBackground()

      when (state) {
        Loading -> ShimmerSettings(modifier = Modifier.padding(innerPadding))
        is Failure -> {
          FailureScreen(
            modifier = Modifier.padding(innerPadding),
            title = Strings.bankSyncSettingsFailureTitle,
            reason = state.cause ?: Strings.bankSyncSettingsFailureMissing,
            action =
              FailureAction(
                text = { Strings.navBack },
                icon = AktualIcons.CheveronLeft,
                onClick = { onAction(NavigateBack) },
              ),
          )
        }
        is Editing -> {
          BankSyncSettingsContent(
            modifier = Modifier.hazedTopBarContent(hazeState, innerPadding),
            state = state,
            scrollState = scrollState,
            contentPadding = hazedTopBarContentPadding(hazeState, innerPadding),
            onAction = onAction,
          )
        }
      }

      Column(modifier = Modifier.align(BottomCenter)) {
        EditFabs(
          saveText = Strings.commonSave,
          discardText = Strings.commonDiscard,
          onSave = { onAction(SaveSettings) },
          onDiscard = { onAction(RevertSettings) },
          isSaveVisible = hasChanges,
          isExpanded = scrollState.isScrollingUp(),
        )
        BottomSpacing()
      }
    }
  }

  if (showDiscardDialog) {
    DiscardChangesDialog(
      title = Strings.commonDiscardChanges,
      message = Strings.bankSyncSettingsDiscardMessage,
      confirm = Strings.commonDiscard,
      cancel = Strings.commonKeepEditing,
      onDiscard = {
        showDiscardDialog = false
        onAction(NavigateBack)
      },
      onCancel = { showDiscardDialog = false },
    )
  }
}

/** Keep in sync with [ShimmerSettings] */
@Composable
private fun BankSyncSettingsContent(
  state: BankSyncSettingsState.Editing,
  scrollState: ScrollState,
  contentPadding: PaddingValues,
  onAction: OnAction<BankSyncSettingsAction>,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier =
      modifier
        .fillMaxSize()
        .verticalScrollWithBar(scrollState, contentPadding)
        .padding(contentPadding)
        .limitContentWidth()
        .padding(Dimens.ScreenPadding),
    verticalArrangement = Arrangement.spacedBy(BankSyncDS.settingsItemSpacing),
  ) {
    // Investment accounts only import their balance, so have no transactions to map
    if (state.importTransactions) {
      FieldMappingGroup(
        direction = state.direction,
        fields = state.fields,
        onAction = onAction,
      )
    }

    OptionsGroup(state = state, onAction = onAction)

    UnlinkButton(accountName = state.accountName, onConfirm = { onAction(UnlinkAccount) })

    Spacer(Modifier.height(FabClearance))
    BottomSpacing()
  }
}

// Stands in for the field mapping and options groups while the settings load
/** Keep in sync with [BankSyncSettingsContent] */
@Composable
private fun ShimmerSettings(modifier: Modifier = Modifier) {
  Column(
    modifier =
      modifier
        .fillMaxSize()
        .limitContentWidth()
        .padding(Dimens.ScreenPadding)
        .shimmer(rememberShimmer(Window)),
    verticalArrangement = Arrangement.spacedBy(BankSyncDS.settingsItemSpacing),
  ) {
    ShimmerGroup {
      ShimmerBlock(Modifier.fillMaxWidth().height(BankSyncDS.shimmerToggleHeight))
      repeat(BankSyncDS.SHIMMER_MAPPED_FIELDS) {
        ShimmerGroupRow {
          Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(BankSyncDS.settingsLabelSpacing),
          ) {
            ShimmerLine(typography.bodyLarge, Modifier.fillMaxWidth(fraction = 0.4f))
            ShimmerBlock(Modifier.fillMaxWidth().height(BankSyncDS.shimmerDropDownHeight))
          }
        }
      }
    }

    ShimmerGroup {
      repeat(BankSyncDS.SHIMMER_OPTIONS) {
        ShimmerGroupRow {
          ShimmerLine(typography.bodyLarge, Modifier.weight(1f))
          ShimmerBlock(
            Modifier.size(
              width = BankSyncDS.shimmerSwitchWidth,
              height = BankSyncDS.shimmerSwitchHeight,
            ),
            CircleShape,
          )
        }
      }
    }
  }
}

@Composable
private fun ShimmerGroup(content: @Composable ColumnScope.() -> Unit) {
  Column(
    modifier =
      Modifier.fillMaxWidth()
        .background(colors.settingsCardBackground, RounderCardShape)
        .border(1.dp, colors.settingsCardBorder, RounderCardShape)
        .padding(BankSyncDS.shimmerGroupPadding),
    verticalArrangement = Arrangement.spacedBy(BankSyncDS.settingsFieldSpacing),
  ) {
    ShimmerLine(
      typography.labelMedium.copy(fontWeight = SemiBold),
      Modifier.fillMaxWidth(fraction = 0.3f),
    )
    content()
  }
}

@Composable
private fun ShimmerGroupRow(content: @Composable RowScope.() -> Unit) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(BankSyncDS.settingsFieldSpacing),
    verticalAlignment = CenterVertically,
  ) {
    ShimmerBlock(Modifier.size(BankSyncDS.shimmerIconSize))
    content()
  }
}

private val UnlinkButtonPadding = PaddingValues(all = Dimens.Huge)

@Composable
private fun UnlinkButton(
  accountName: String?,
  onConfirm: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var showConfirm by remember { mutableStateOf(false) }

  AktualButton(
    modifier = modifier.fillMaxWidth(),
    text = Strings.bankSyncSettingsUnlink,
    kind = Destructive,
    contentPadding = UnlinkButtonPadding,
    onClick = { showConfirm = true },
  )

  if (showConfirm) {
    AktualAlertDialog(
      title = Strings.bankSyncSettingsUnlinkTitle,
      onDismissRequest = { showConfirm = false },
      buttons = {
        DialogTextButton(
          text = Strings.commonCancel,
          onClick = { showConfirm = false },
        )
        DialogTextButton(
          kind = Destructive,
          text = Strings.bankSyncSettingsUnlinkConfirm,
          onClick = {
            showConfirm = false
            onConfirm()
          },
        )
      },
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(BankSyncDS.headerSpacing)) {
        Text(Strings.bankSyncSettingsUnlinkMessage(accountName ?: Strings.bankSyncUnnamedAccount))
        Text(Strings.bankSyncSettingsUnlinkDetail)
      }
    }
  }
}

@Composable
private fun FieldMappingGroup(
  direction: TransactionDirection,
  fields: ImmutableList<MappedFieldRow>?,
  onAction: OnAction<BankSyncSettingsAction>,
  modifier: Modifier = Modifier,
) {
  PreferenceGroup(
    modifier = modifier.fillMaxWidth(),
    title = Strings.bankSyncSettingsMapping,
    subtitle = if (fields == null) Strings.bankSyncSettingsNoFields else null,
  ) {
    AktualSlidingToggleButton(
      modifier = Modifier.fillMaxWidth().padding(BankSyncDS.settingsTogglePadding),
      selected = direction,
      options = Directions,
      onSelect = { onAction(SetDirection(it)) },
      string = { directionString(it) },
    )

    fields?.fastForEach { row ->
      MappedFieldItem(row = row, onSelect = { onAction(SetMapping(row.field, it)) })
    }
  }
}

@Composable
private fun MappedFieldItem(
  row: MappedFieldRow,
  onSelect: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val options = remember(row.options) { row.options.map { it.field }.toImmutableList() }

  BasicPreferenceItem(
    modifier = modifier,
    title = fieldString(row.field),
    subtitle = row.example?.let { Strings.bankSyncSettingsExample(it) },
    icon = fieldIcon(row.field),
    onClick = null,
    bottomContent = {
      AktualExposedDropDownMenu(
        modifier =
          Modifier.fillMaxWidth().padding(horizontal = Dimens.Large).padding(bottom = Dimens.Large),
        value = row.selected,
        onValueChange = { it?.let(onSelect) },
        options = options,
        string = { it ?: Strings.commonNone },
        isEnabled = options.isNotEmpty(),
      )
    },
  )
}

@Composable
private fun OptionsGroup(
  state: BankSyncSettingsState.Editing,
  onAction: OnAction<BankSyncSettingsAction>,
  modifier: Modifier = Modifier,
) {
  PreferenceGroup(
    modifier = modifier.fillMaxWidth(),
    title = Strings.commonOptions,
  ) {
    BooleanPreferenceItem(
      value = state.importPending,
      onValueChange = { onAction(SetToggle(ImportPending, it)) },
      title = Strings.bankSyncSettingsImportPending,
      subtitle = null,
      icon = MaterialIcons.Timer,
      enabled = state.importTransactions,
    )
    BooleanPreferenceItem(
      value = state.importNotes,
      onValueChange = { onAction(SetToggle(ImportNotes, it)) },
      title = Strings.bankSyncSettingsImportNotes,
      subtitle = null,
      icon = AktualIcons.Pencil1,
      enabled = state.importTransactions,
    )
    BooleanPreferenceItem(
      value = state.reimportDeleted,
      onValueChange = { onAction(SetToggle(ReimportDeleted, it)) },
      title = Strings.bankSyncSettingsReimportDeleted,
      subtitle = Strings.bankSyncSettingsReimportDeletedHint,
      icon = AktualIcons.Refresh,
      enabled = state.importTransactions,
    )
    BooleanPreferenceItem(
      value = state.updateDates,
      onValueChange = { onAction(SetToggle(UpdateDates, it)) },
      title = Strings.bankSyncSettingsUpdateDates,
      subtitle = Strings.bankSyncSettingsUpdateDatesHint,
      icon = AktualIcons.Calendar3,
      enabled = state.importTransactions,
    )
    BooleanPreferenceItem(
      value = !state.importTransactions,
      onValueChange = { onAction(SetToggle(ImportTransactions, !it)) },
      title = Strings.bankSyncSettingsInvestment,
      subtitle = Strings.bankSyncSettingsInvestmentHint,
      icon = AktualIcons.Reports,
    )
  }
}

private val Directions = TransactionDirection.entries.toImmutableList()

@Composable
private fun directionString(direction: TransactionDirection): String =
  when (direction) {
    Payment -> Strings.commonPayment
    Deposit -> Strings.commonDeposit
  }

@Composable
private fun fieldString(field: MappedField): String =
  when (field) {
    Date -> Strings.commonDate
    Payee -> Strings.commonPayee
    Notes -> Strings.commonNotes
  }

private fun fieldIcon(field: MappedField): ImageVector =
  when (field) {
    Date -> AktualIcons.Calendar3
    Payee -> MaterialIcons.Badge
    Notes -> AktualIcons.Pencil1
  }

@PortraitPreview
@Composable
private fun PreviewBankSyncSettingsScaffold(
  @PreviewParameter(BankSyncSettingsStateProvider::class)
  params: ColorParams<BankSyncSettingsState>,
) = PreviewWithColorParams(params) { BankSyncSettingsScaffold(state = this, onAction = {}) }

internal val PreviewEditing =
  BankSyncSettingsState.Editing(
    accountName = "Current account",
    importTransactions = true,
    importPending = true,
    importNotes = true,
    reimportDeleted = true,
    updateDates = false,
    direction = Payment,
    fields =
      persistentListOf(
        MappedFieldRow(
          field = Date,
          selected = "date",
          options =
            persistentListOf(
              FieldOption("date", "2026-09-30"),
              FieldOption("bookingDate", "2026-09-30"),
            ),
        ),
        MappedFieldRow(
          field = Payee,
          selected = "payeeName",
          options =
            persistentListOf(
              FieldOption("payeeName", "Tesco"),
              FieldOption("creditorName", "TESCO STORES 1234"),
            ),
        ),
        MappedFieldRow(
          field = Notes,
          selected = "notes",
          options = persistentListOf(),
        ),
      ),
    hasChanges = true,
  )

private class BankSyncSettingsStateProvider :
  ColorParamsProvider<BankSyncSettingsState>(
    "Editing" to PreviewEditing,
    "No fields" to PreviewEditing.copy(fields = null, hasChanges = false),
    "No import" to PreviewEditing.copy(importTransactions = false),
    "Loading" to Loading,
    "Failure" to BankSyncSettingsState.Failure(cause = null),
  )

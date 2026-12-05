package aktual.budget.sync.components

import aktual.budget.model.BudgetId
import aktual.budget.sync.vm.KeyPasswordState
import aktual.budget.sync.vm.SyncBudgetViewModel
import aktual.budget.sync.vm.SyncOverallState
import aktual.budget.sync.vm.SyncStep
import aktual.budget.sync.vm.SyncStepState
import aktual.core.icons.AktualIcons
import aktual.core.icons.CheckCircle1
import aktual.core.icons.ExclamationOutline
import aktual.core.icons.LockClosed
import aktual.core.icons.ViewHide
import aktual.core.icons.ViewShow
import aktual.core.l10n.Strings
import aktual.core.model.Password
import aktual.core.model.ServerUrl
import aktual.core.ui.AktualButton
import aktual.core.ui.AktualIconButton
import aktual.core.ui.AktualModalBottomSheet
import aktual.core.ui.AktualTextField
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.ColorParams
import aktual.core.ui.Dimens
import aktual.core.ui.ErrorBanner
import aktual.core.ui.OnAction
import aktual.core.ui.PasswordTransformation
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.RounderCardShape
import aktual.core.ui.highlighted
import aktual.core.ui.padding
import aktual.core.ui.tabular
import aktual.core.ui.verticalScrollWithBar
import aktual.theme.Colors
import androidx.compose.animation.CapturedAnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEach
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.coroutines.flow.first

@Composable
fun SyncBudgetSheet(
  budgetId: BudgetId,
  budgetName: String,
  serverUrl: ServerUrl?,
  onSyncComplete: () -> Unit,
  onDismissRequest: () -> Unit,
  viewModel: SyncBudgetViewModel = syncBudgetViewModel(budgetId),
) {
  val uriHandler = LocalUriHandler.current
  val stepStates by viewModel.stepStates.collectAsStateWithLifecycle()
  val passwordState by viewModel.passwordState.collectAsStateWithLifecycle()
  val overallState by viewModel.overallState.collectAsStateWithLifecycle()

  val currentOnSyncComplete by rememberUpdatedState(onSyncComplete)
  LaunchedEffect(viewModel) {
    viewModel.overallState.first { it == Succeeded }
    currentOnSyncComplete()
  }

  val cancel = {
    viewModel.clearBudget()
    onDismissRequest()
  }

  // Gestures are off, so a half-open sheet couldn't be dragged up to show the password field
  AktualModalBottomSheet(
    onDismissRequest = cancel,
    sheetState =
      rememberBottomSheetState(initialValue = Hidden, enabledValues = setOf(Hidden, Expanded)),
    isDismissible = false,
  ) {
    SyncBudgetSheetContent(
      budgetName = budgetName,
      serverUrl = serverUrl,
      overallState = overallState,
      stepStates = stepStates,
      passwordState = passwordState,
      onAction = { action ->
        when (action) {
          Retry -> viewModel.start()
          ConfirmKeyPassword -> viewModel.confirmKeyPassword()
          is EnterKeyPassword -> viewModel.enterKeyPassword(action.input)
          LearnMore -> uriHandler.openUri(LEARN_MORE_URL)
          Cancel -> cancel()
        }
      },
    )
  }
}

@Composable
private fun syncBudgetViewModel(budgetId: BudgetId): SyncBudgetViewModel =
  assistedMetroViewModel<SyncBudgetViewModel, SyncBudgetViewModel.Factory>(
    key = budgetId.toString(),
    createViewModel = { create(budgetId) },
  )

@Composable
private fun SyncBudgetSheetContent(
  budgetName: String,
  serverUrl: ServerUrl?,
  overallState: SyncOverallState,
  stepStates: ImmutableMap<SyncStep, SyncStepState>,
  passwordState: KeyPasswordState,
  onAction: OnAction<SyncBudgetAction>,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier =
      modifier
        .fillMaxWidth()
        .verticalScrollWithBar()
        .padding(horizontal = Dimens.Huge)
        .padding(bottom = 24.dp),
    verticalArrangement = Arrangement.spacedBy(Dimens.VeryLarge + Dimens.Large),
  ) {
    Header(budgetName, serverUrl, overallState, stepStates, passwordState)

    Row(horizontalArrangement = Arrangement.spacedBy(Dimens.Medium)) {
      SyncStep.entries.fastForEach { step ->
        ProgressSegment(
          state = stepStates[step] ?: NotStarted,
          modifier = Modifier.weight(1f),
        )
      }
    }

    StepList(stepStates)

    val failure = stepStates.values.firstNotNullOfOrNull { it as? Failed }
    CapturedAnimatedVisibility(visible = failure != null, enter = Enter, exit = Exit) {
      failure?.let { ErrorBanner(text = it.moreInfo) }
    }

    CapturedAnimatedVisibility(visible = passwordState is Active, enter = Enter, exit = Exit) {
      (passwordState as? Active)?.let { PasswordEntry(it, onAction) }
    }

    CapturedAnimatedVisibility(visible = overallState != Succeeded, enter = Enter, exit = Exit) {
      Buttons(overallState, passwordState, onAction)
    }
  }
}

@Composable
private fun Header(
  budgetName: String,
  serverUrl: ServerUrl?,
  overallState: SyncOverallState,
  stepStates: ImmutableMap<SyncStep, SyncStepState>,
  passwordState: KeyPasswordState,
) {
  Column(verticalArrangement = Arrangement.spacedBy(Dimens.Medium)) {
    val title =
      when {
        passwordState is Active -> Strings.syncDownloadTitlePassword
        overallState == Failed -> Strings.syncDownloadTitleFailed
        overallState == Succeeded -> Strings.syncDownloadTitleDone
        stepStates[ValidatingDatabase] is InProgress -> Strings.syncDownloadTitleOpening
        else -> Strings.syncDownloadTitle
      }

    Text(
      modifier = Modifier.semantics { heading() },
      text = title,
      style = typography.headlineSmall,
      color = if (overallState == Failed) colors.errorText else colors.text,
    )

    Text(
      text =
        if (serverUrl == null) {
          budgetName
        } else {
          Strings.syncDownloadSubtitle(budgetName, serverUrl.baseUrl)
        },
      style = typography.bodyMedium,
      color = colors.textSecondary,
    )
  }
}

@Composable
private fun ProgressSegment(state: SyncStepState, modifier: Modifier = Modifier) {
  val segmentModifier = modifier.height(SEGMENT_HEIGHT).clip(SegmentShape)
  val track = colors.tableBorder
  when (state) {
    NotStarted -> Box(segmentModifier.background(track))

    IndefiniteProgress ->
      LinearProgressIndicator(
        modifier = segmentModifier,
        color = colors.buttonPrimaryBackground,
        trackColor = track,
        gapSize = 0.dp,
      )

    is DefiniteProgress ->
      LinearProgressIndicator(
        progress = { state.progress.floatValue / 100f },
        modifier = segmentModifier,
        color = colors.buttonPrimaryBackground,
        trackColor = track,
        gapSize = 0.dp,
        drawStopIndicator = {},
      )

    is Stopped -> Box(segmentModifier.background(state.tint(colors)))
  }
}

@Composable
private fun StepList(stepStates: ImmutableMap<SyncStep, SyncStepState>) {
  Column(
    modifier =
      Modifier.fillMaxWidth()
        .clip(RounderCardShape)
        .background(colors.highlighted(colors.modalBackground), RounderCardShape)
        .padding(Dimens.Huge.padding),
    verticalArrangement = Arrangement.spacedBy(Dimens.Huge),
  ) {
    SyncStep.entries.fastForEach { step ->
      StepRow(step = step, state = stepStates[step] ?: NotStarted)
    }
  }
}

@Composable
private fun StepRow(step: SyncStep, state: SyncStepState) {
  Row(
    horizontalArrangement = Arrangement.spacedBy(Dimens.VeryLarge + Dimens.Medium),
    verticalAlignment = CenterVertically,
  ) {
    StepIcon(step, state)

    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = step.label(),
        style = typography.bodyLarge,
        fontWeight = Medium,
      )
      Text(
        text = step.info(state),
        style = typography.bodyMedium.tabular(),
        color = if (state is Stopped) state.infoColor(colors) else colors.textSecondary,
      )
    }

    if (state is DefiniteProgress) {
      Text(
        text = state.progress.toString(),
        style = typography.bodyMedium.tabular(),
        fontWeight = SemiBold,
      )
    }
  }
}

@Composable
private fun StepIcon(step: SyncStep, state: SyncStepState) {
  val modifier = Modifier.size(ICON_SIZE)
  val accent = colors.buttonPrimaryBackground
  val track = colors.tableBorder
  when (state) {
    NotStarted ->
      Box(
        modifier = modifier.border(2.dp, track, CircleShape),
        contentAlignment = Center,
      ) {
        Text(text = "${step.ordinal + 1}", style = typography.labelMedium)
      }

    IndefiniteProgress ->
      CircularProgressIndicator(
        modifier = modifier,
        color = accent,
        trackColor = track,
        strokeWidth = STROKE_WIDTH,
      )

    is DefiniteProgress ->
      CircularProgressIndicator(
        progress = { state.progress.floatValue / 100f },
        modifier = modifier,
        color = accent,
        trackColor = track,
        strokeWidth = STROKE_WIDTH,
        gapSize = 0.dp,
      )

    is Failed ->
      Icon(
        modifier = modifier,
        imageVector = AktualIcons.ExclamationOutline,
        contentDescription = Strings.syncDownloadFailed,
        tint = colors.errorText,
      )

    NeedsPassword ->
      Box(modifier = modifier, contentAlignment = Center) {
        Icon(
          modifier = Modifier.size(20.dp),
          imageVector = AktualIcons.LockClosed,
          contentDescription = Strings.syncDownloadOpenPassword,
          tint = colors.warningText,
        )
      }

    Succeeded ->
      Icon(
        modifier = modifier,
        imageVector = AktualIcons.CheckCircle1,
        contentDescription = null,
        tint = colors.noticeText,
      )
  }
}

@Composable
private fun PasswordEntry(state: KeyPasswordState.Active, onAction: OnAction<SyncBudgetAction>) {
  Column(verticalArrangement = Arrangement.spacedBy(Dimens.VeryLarge)) {
    Text(
      text = buildPasswordText(colors, onAction),
      style = typography.bodyMedium,
      color = colors.textSecondary,
    )

    val keyboard = LocalSoftwareKeyboardController.current
    var passwordVisible by remember { mutableStateOf(false) }
    val textState = rememberTextFieldState(initialText = state.input.value)
    LaunchedEffect(textState) {
      snapshotFlow { textState.text.toString() }
        .collect { text -> onAction(EnterKeyPassword(Password(text))) }
    }

    AktualTextField(
      modifier = Modifier.fillMaxWidth(),
      state = textState,
      placeholderText = Strings.syncPasswordPlaceholder,
      singleLine = true,
      outputTransformation = if (passwordVisible) null else PasswordTransformation,
      keyboardOptions =
        KeyboardOptions(
          autoCorrectEnabled = false,
          capitalization = None,
          keyboardType = KeyboardType.Password,
          imeAction = Go,
        ),
      onKeyboardAction = { _ ->
        keyboard?.hide()
        onAction(ConfirmKeyPassword)
      },
      trailingIcon = {
        AktualIconButton(
          imageVector = if (passwordVisible) AktualIcons.ViewHide else AktualIcons.ViewShow,
          contentDescription =
            if (passwordVisible) Strings.syncPasswordHide else Strings.syncPasswordShow,
          onClick = { passwordVisible = !passwordVisible },
        )
      },
      isError = state.isWrong,
      supportingText =
        if (state.isWrong) {
          { Text(text = Strings.syncPasswordWrong, color = colors.errorText) }
        } else {
          null
        },
    )
  }
}

@Composable
private fun Buttons(
  overallState: SyncOverallState,
  passwordState: KeyPasswordState,
  onAction: OnAction<SyncBudgetAction>,
) {
  Row(horizontalArrangement = Arrangement.spacedBy(Dimens.VeryLarge)) {
    AktualButton(
      modifier = Modifier.weight(1f),
      text = Strings.syncCancel,
      onClick = { onAction(Cancel) },
    )

    when {
      passwordState is Active ->
        AktualButton(
          modifier = Modifier.weight(1f),
          text = Strings.syncPasswordUnlock,
          kind = Primary,
          isEnabled = passwordState.input.value.isNotEmpty(),
          onClick = { onAction(ConfirmKeyPassword) },
        )

      overallState == Failed ->
        AktualButton(
          modifier = Modifier.weight(1f),
          text = Strings.syncRetry,
          kind = Primary,
          onClick = { onAction(Retry) },
        )
    }
  }
}

@Composable
private fun SyncStep.label(): String =
  when (this) {
    FetchingFileInfo -> Strings.syncDownloadStepInfo
    DownloadingDatabase -> Strings.syncDownloadStepDownload
    ValidatingDatabase -> Strings.syncDownloadStepOpen
  }

@Composable
private fun SyncStep.info(state: SyncStepState): String =
  when (state) {
    is Failed -> Strings.syncDownloadFailed
    NotStarted ->
      if (this == ValidatingDatabase) {
        Strings.syncDownloadOpenWaiting
      } else {
        Strings.syncDownloadWaiting
      }
    is DefiniteProgress ->
      Strings.syncDownloadProgress(state.read.toString(), state.total.toString())
    IndefiniteProgress ->
      when (this) {
        FetchingFileInfo -> Strings.syncDownloadInfoActive
        DownloadingDatabase -> Strings.syncDownloadStarting
        ValidatingDatabase -> Strings.syncDownloadOpenActive
      }
    NeedsPassword -> Strings.syncDownloadOpenPassword
    Succeeded ->
      when (this) {
        FetchingFileInfo -> Strings.syncDownloadInfoDone
        DownloadingDatabase -> Strings.syncDownloadDone
        ValidatingDatabase -> Strings.syncDownloadOpenDone
      }
  }

@Stable
private fun SyncStepState.Stopped.tint(colors: Colors): Color =
  when (this) {
    is SyncStepState.Failed -> colors.errorText
    SyncStepState.NeedsPassword -> colors.warningText
    Succeeded -> colors.buttonPrimaryBackground
  }

@Stable
private fun SyncStepState.Stopped.infoColor(colors: Colors): Color =
  when (this) {
    is SyncStepState.Failed -> colors.errorText
    SyncStepState.NeedsPassword -> colors.warningText
    Succeeded -> colors.textSecondary
  }

@Stable
@Composable
private fun buildPasswordText(
  colors: Colors,
  onAction: OnAction<SyncBudgetAction>,
): AnnotatedString = buildAnnotatedString {
  append(Strings.syncPasswordText)
  append(" ")

  val style = SpanStyle(color = colors.pageTextLink, textDecoration = Underline)
  val link =
    LinkAnnotation.Clickable(
      tag = Tags.KeyPasswordLearnMore,
      linkInteractionListener = { onAction(LearnMore) },
    )
  withStyle(style) { withLink(link) { append(Strings.syncPasswordLearnMore) } }
}

private val Enter = fadeIn() + expandVertically()
private val Exit = fadeOut() + shrinkVertically()

private val ICON_SIZE = 28.dp
private val STROKE_WIDTH = 3.dp
private val SEGMENT_HEIGHT = 6.dp
private val SegmentShape = RoundedCornerShape(3.dp)

private const val LEARN_MORE_URL =
  "https://actualbudget.org/docs/getting-started/sync/#end-to-end-encryption"

@Preview
@Composable
private fun PreviewSyncBudgetSheet(
  @PreviewParameter(SyncBudgetSheetProvider::class) params: ColorParams<SyncBudgetSheetParams>,
) =
  PreviewWithColorParams(params, isModal = true) {
    SyncBudgetSheetContent(
      budgetName = "My Finances",
      serverUrl = ServerUrl("https://budget.example.com"),
      overallState = overallState,
      stepStates = stepStates,
      passwordState = passwordState,
      onAction = {},
    )
  }

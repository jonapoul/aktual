package aktual.budget.tags.ui.edit

import aktual.budget.model.TagId
import aktual.budget.tags.vm.edit.DuplicateName
import aktual.budget.tags.vm.edit.EditTagState
import aktual.budget.tags.vm.edit.EditTagViewModel
import aktual.core.icons.AktualIcons
import aktual.core.icons.AlertTriangle
import aktual.core.icons.CheveronLeft
import aktual.core.icons.material.MaterialIcons
import aktual.core.icons.material.SearchOff
import aktual.core.l10n.Strings
import aktual.core.nav.BackNavigator
import aktual.core.ui.AktualAlertDialog
import aktual.core.ui.AktualTextField
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.AktualTopAppBar
import aktual.core.ui.AnimatedFlowRow
import aktual.core.ui.BackHandler
import aktual.core.ui.BackOrDiscardButton
import aktual.core.ui.BottomSpacing
import aktual.core.ui.CardColumn
import aktual.core.ui.CardShape
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.DialogTextButton
import aktual.core.ui.Dimens
import aktual.core.ui.DiscardChangesDialog
import aktual.core.ui.EditFabs
import aktual.core.ui.FabClearance
import aktual.core.ui.FailureAction
import aktual.core.ui.FailureScreen
import aktual.core.ui.HazedTopBarState
import aktual.core.ui.OnAction
import aktual.core.ui.PageBackground
import aktual.core.ui.PortraitPreview
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.TextFieldShape
import aktual.core.ui.VerticalSpacer
import aktual.core.ui.hazedTopBar
import aktual.core.ui.hazedTopBarContent
import aktual.core.ui.hazedTopBarContentPadding
import aktual.core.ui.isScrollingUp
import aktual.core.ui.limitContentWidth
import aktual.core.ui.rememberHazedTopBarState
import aktual.core.ui.verticalScrollWithBar
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment.Companion.BottomCenter
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.valentinilk.shimmer.rememberShimmer
import com.valentinilk.shimmer.shimmer
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel

@Composable
fun EditTagScreen(
  id: TagId?,
  back: BackNavigator,
  modifier: Modifier = Modifier,
  viewModel: EditTagViewModel = editTagViewModel(id),
) {
  val state by viewModel.state.collectAsStateWithLifecycle()
  val hasUnsavedChanges by viewModel.hasUnsavedChanges.collectAsStateWithLifecycle()
  val canSave by viewModel.canSave.collectAsStateWithLifecycle()
  val duplicateName by viewModel.duplicateName.collectAsStateWithLifecycle()
  val saveError by viewModel.saveError.collectAsStateWithLifecycle()

  // navigate away only once the tag has actually been persisted
  LaunchedEffect(viewModel) {
    viewModel.events.collect { event ->
      when (event) {
        FinishedSaving -> back()
      }
    }
  }

  EditTagScaffold(
    modifier = modifier,
    state = state,
    hasChanges = hasUnsavedChanges,
    canSave = canSave,
    duplicateName = duplicateName,
    saveError = saveError,
    onAction = { action ->
      when (action) {
        SaveTag -> viewModel.save()
        RevertTag -> viewModel.revert()
        is SetTag -> viewModel.setTag(action.tag)
        is SetDescription -> viewModel.setDescription(action.description)
        is SetColor -> viewModel.setColor(action.color)
        is SetColorError -> viewModel.setColorError(action.isError)
        DismissSaveError -> viewModel.dismissSaveError()
        NavigateBack -> back()
      }
    },
  )
}

@Composable
private fun editTagViewModel(id: TagId?) =
  assistedMetroViewModel<EditTagViewModel, EditTagViewModel.Factory>(key = id.toString()) {
    create(id)
  }

@Composable
private fun EditTagScaffold(
  state: EditTagState,
  hasChanges: Boolean,
  canSave: Boolean,
  onAction: OnAction<EditTagAction>,
  modifier: Modifier = Modifier,
  duplicateName: DuplicateName? = null,
  saveError: String? = null,
) {
  val editing = state as? Editing

  val tagState = rememberTextFieldState()
  val descriptionState = rememberTextFieldState()

  // seed the fields once, when the tag finishes loading
  SideEffect(editing != null) {
    val loaded = editing ?: return@SideEffect
    tagState.setTextAndPlaceCursorAtEnd(loaded.initialTag)
    descriptionState.setTextAndPlaceCursorAtEnd(loaded.initialDescription)
  }

  // mirror field edits into the view model, which owns the working state + change tracking
  LaunchedEffect(Unit) {
    snapshotFlow { tagState.text.toString() }.collect { onAction(SetTag(it)) }
  }
  LaunchedEffect(Unit) {
    snapshotFlow { descriptionState.text.toString() }.collect { onAction(SetDescription(it)) }
  }

  var showDiscardDialog by remember { mutableStateOf(false) }

  BackHandler(enabled = hasChanges) { showDiscardDialog = true }

  val hazeState = rememberHazedTopBarState()
  val scrollState = rememberScrollState()

  Scaffold(
    modifier = modifier.fillMaxSize().imePadding(),
    topBar = {
      EditTagTopBar(
        editing = editing,
        hazeState = hazeState,
        scrollState = scrollState,
        hasChanges = hasChanges,
        onBack = { onAction(NavigateBack) },
        onDiscard = { showDiscardDialog = true },
      )
    },
  ) { innerPadding ->
    Box(modifier = Modifier.fillMaxSize()) {
      PageBackground()

      when (state) {
        Loading -> ShimmerEditTag(modifier = Modifier.padding(innerPadding))

        is Editing ->
          EditTagContent(
            modifier = Modifier.hazedTopBarContent(hazeState, innerPadding),
            tagState = tagState,
            descriptionState = descriptionState,
            color = state.color,
            duplicateName = duplicateName,
            onColorChange = { onAction(SetColor(it)) },
            onColorError = { onAction(SetColorError(it)) },
            scrollState = scrollState,
            contentPadding = hazedTopBarContentPadding(hazeState, innerPadding),
          )

        is Failure ->
          FailureScreen(
            modifier = Modifier.padding(innerPadding),
            title = Strings.tagsEditFailurePrefix,
            icon = if (state.cause == null) MaterialIcons.SearchOff else AktualIcons.AlertTriangle,
            reason = state.cause ?: Strings.tagsEditNotFound,
            action =
              FailureAction(
                text = { Strings.navBack },
                icon = AktualIcons.CheveronLeft,
                onClick = { onAction(NavigateBack) },
              ),
          )
      }

      // New tags always show save, since there's nothing saved to compare against
      Column(modifier = Modifier.align(BottomCenter)) {
        EditFabs(
          saveText = Strings.commonSave,
          discardText = Strings.commonDiscard,
          onSave = { onAction(SaveTag) },
          onDiscard = {
            editing?.let { tag ->
              tagState.setTextAndPlaceCursorAtEnd(tag.initialTag)
              descriptionState.setTextAndPlaceCursorAtEnd(tag.initialDescription)
            }
            onAction(RevertTag)
          },
          isSaveVisible = editing != null && (editing.isNew || hasChanges),
          isDiscardVisible = hasChanges,
          canSave = canSave,
          isExpanded = scrollState.isScrollingUp(),
        )
        BottomSpacing()
      }

      if (showDiscardDialog) {
        DiscardChangesDialog(
          title = Strings.commonDiscardChanges,
          message = Strings.commonUnsavedChangesLost,
          confirm = Strings.commonDiscard,
          cancel = Strings.commonCancel,
          onDiscard = {
            showDiscardDialog = false
            onAction(NavigateBack)
          },
          onCancel = { showDiscardDialog = false },
        )
      }

      if (saveError != null) {
        SaveErrorDialog(message = saveError, onDismiss = { onAction(DismissSaveError) })
      }
    }
  }
}

@Composable
private fun EditTagTopBar(
  editing: EditTagState.Editing?,
  hazeState: HazedTopBarState,
  scrollState: ScrollState,
  hasChanges: Boolean,
  onBack: () -> Unit,
  onDiscard: () -> Unit,
) {
  AktualTopAppBar(
    modifier = Modifier.hazedTopBar(hazeState, scrollState),
    scrollBehavior = hazeState.scrollBehavior,
    navigationIcon = {
      BackOrDiscardButton(
        hasChanges = hasChanges,
        discardText = Strings.commonDiscard,
        onBack = onBack,
        onDiscard = onDiscard,
      )
    },
    title = {
      editing?.let {
        Text(text = if (it.isNew) Strings.tagsCreateTitle else Strings.tagsEditTitle)
      }
    },
  )
}

@Composable
private fun SaveErrorDialog(message: String, onDismiss: () -> Unit) {
  AktualAlertDialog(
    title = Strings.tagsSaveFailureTitle,
    highlight = colors.errorText,
    onDismissRequest = onDismiss,
    buttons = { DialogTextButton(text = Strings.commonOk, onClick = onDismiss) },
    content = { Text(message) },
  )
}

/** Keep in sync with [ShimmerEditTag] */
@Composable
private fun EditTagContent(
  tagState: TextFieldState,
  descriptionState: TextFieldState,
  color: Color?,
  duplicateName: DuplicateName?,
  onColorChange: (Color?) -> Unit,
  onColorError: (Boolean) -> Unit,
  scrollState: ScrollState,
  contentPadding: PaddingValues,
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
    verticalArrangement = Arrangement.spacedBy(EditTagDS.fieldSpacing),
  ) {
    EditTagCard {
      Field(label = Strings.commonTag, required = true) {
        val isBlank = tagState.text.isBlank()
        val error =
          when {
            isBlank -> Strings.commonRequired
            duplicateName == Visible -> Strings.tagsCreateTagDuplicate
            duplicateName == Hidden -> Strings.tagsCreateTagDuplicateHidden
            else -> null
          }
        AktualTextField(
          modifier = Modifier.fillMaxWidth(),
          state = tagState,
          inputTransformation = TagNameInputTransformation,
          singleLine = true,
          placeholderText = Strings.tagsCreateTagPlaceholder,
          isError = error != null,
          supportingText = error?.let { { Text(it) } },
        )
      }

      Field(label = Strings.tagsCreateDescriptionLabel) {
        AktualTextField(
          modifier = Modifier.fillMaxWidth(),
          state = descriptionState,
          placeholderText = Strings.tagsCreateDescriptionPlaceholder,
          keyboardOptions = KeyboardOptions(capitalization = Sentences),
        )
      }
    }

    EditTagCard {
      Field(label = Strings.tagsCreateColorLabel) {
        TagColorPicker(
          modifier = Modifier.fillMaxWidth(),
          color = color,
          onColorChange = onColorChange,
          onErrorChange = onColorError,
        )
      }
    }

    // Room to scroll the colour picker out from under the save button
    VerticalSpacer(FabClearance)
    BottomSpacing()
  }
}

// Stands in for the tag, description and colour fields while the tag loads
/** Keep in sync with [EditTagContent] */
@Composable
private fun ShimmerEditTag(modifier: Modifier = Modifier) {
  val bar = Modifier.background(colors.text, CardShape)
  val field = Modifier.background(colors.text, TextFieldShape)
  val label = bar.size(width = EditTagDS.shimmerLabelWidth, height = EditTagDS.shimmerLabelHeight)

  Column(
    modifier =
      modifier
        .fillMaxSize()
        .limitContentWidth()
        .padding(Dimens.ScreenPadding)
        .shimmer(rememberShimmer(Window)),
    verticalArrangement = Arrangement.spacedBy(EditTagDS.fieldSpacing),
  ) {
    Column(
      modifier = Modifier.padding(EditTagDS.cardPadding),
      verticalArrangement = Arrangement.spacedBy(EditTagDS.fieldSpacing),
    ) {
      repeat(times = 2) {
        Column(verticalArrangement = Arrangement.spacedBy(EditTagDS.labelSpacing)) {
          Box(label)
          Box(field.fillMaxWidth().height(EditTagDS.shimmerFieldHeight))
        }
      }
    }

    Column(
      modifier = Modifier.padding(EditTagDS.cardPadding),
      verticalArrangement = Arrangement.spacedBy(EditTagDS.labelSpacing),
    ) {
      Box(label)
      Column(verticalArrangement = Arrangement.spacedBy(EditTagDS.colorPickerSectionSpacing)) {
        Row(
          horizontalArrangement = Arrangement.spacedBy(EditTagDS.colorPickerSectionSpacing),
          verticalAlignment = CenterVertically,
        ) {
          Box(field.weight(1f).height(EditTagDS.shimmerFieldHeight))
          repeat(times = 2) { Box(bar.size(EditTagDS.shimmerIconButtonSize)) }
        }

        AnimatedFlowRow(modifier = Modifier.fillMaxWidth()) {
          repeat(TAG_COLOR_PRESETS.size) { item { Box(bar.size(EditTagDS.colorPresetSize)) } }
        }
      }
    }
  }
}

@Composable
private fun EditTagCard(content: @Composable ColumnScope.() -> Unit) {
  CardColumn(
    modifier = Modifier.fillMaxWidth(),
    contentPadding = EditTagDS.cardPadding,
    verticalArrangement = Arrangement.spacedBy(EditTagDS.fieldSpacing),
    content = content,
  )
}

@Composable
private inline fun Field(
  label: String,
  required: Boolean = false,
  content: @Composable ColumnScope.() -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(EditTagDS.labelSpacing)) {
    val labelText =
      if (required) {
        buildAnnotatedString {
          append(label)
          withStyle(SpanStyle(color = colors.errorText)) { append(" *") }
        }
      } else {
        AnnotatedString(label)
      }
    Text(text = labelText, style = typography.labelLarge)
    content()
  }
}

@PortraitPreview
@Composable
private fun PreviewEditTagScreen(
  @PreviewParameter(EditTagStateProvider::class) params: ColorParams<EditTagState>,
) =
  PreviewWithColorParams(params) {
    EditTagScaffold(state = this, hasChanges = false, canSave = true, onAction = {})
  }

@Suppress("MagicNumber")
private class EditTagStateProvider :
  ColorParamsProvider<EditTagState>(
    "Loading" to Loading,
    "New" to EditTagState.Editing(isNew = true),
    "Existing" to EditTagState.Editing(initialTag = "work", isNew = false),
    "With description" to
      EditTagState.Editing(
        initialTag = "groceries",
        initialDescription = "Food and household shopping",
        color = Color(0xFF388E3C),
        isNew = false,
      ),
    "Failure" to EditTagState.Failure(cause = null),
  )

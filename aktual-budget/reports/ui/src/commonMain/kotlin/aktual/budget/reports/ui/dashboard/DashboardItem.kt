package aktual.budget.reports.ui.dashboard

import aktual.budget.model.CustomReportId
import aktual.budget.reports.components.ChartHeight
import aktual.budget.reports.components.ChartPadding
import aktual.budget.reports.components.PER_TRANSACTION_DATA
import aktual.budget.reports.components.PREVIEW_CASH_FLOW_DATA
import aktual.budget.reports.components.PREVIEW_NET_WORTH_DATA
import aktual.budget.reports.components.ProvideMatchedNumber
import aktual.budget.reports.components.ReportChart
import aktual.budget.reports.components.ShimmerDashboardItem
import aktual.budget.reports.components.dashboardItem
import aktual.budget.reports.components.label
import aktual.budget.reports.ui.Action
import aktual.budget.reports.ui.NUMBER_SIZE_MODES
import aktual.budget.reports.vm.ChartData
import aktual.budget.reports.vm.CustomReportMeta
import aktual.budget.reports.vm.SummaryFontSizeMode
import aktual.budget.reports.vm.UnsupportedData
import aktual.budget.reports.vm.dashboard.DashboardItem
import aktual.budget.reports.vm.dashboard.isRenamable
import aktual.budget.reports.vm.dashboard.name
import aktual.budget.reports.vm.dashboard.numberSizeMode
import aktual.core.icons.AktualIcons
import aktual.core.icons.Pencil1
import aktual.core.icons.Pin
import aktual.core.icons.Trash
import aktual.core.l10n.Strings
import aktual.core.ui.AktualAlertDialog
import aktual.core.ui.AktualAlertDialogContent
import aktual.core.ui.AktualDropdownMenu
import aktual.core.ui.AktualDropdownMenuItem
import aktual.core.ui.AktualSelectableDropdownMenuItem
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.ColorParameters
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.DialogTextButton
import aktual.core.ui.OnAction
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.PreviewWithColors
import aktual.core.ui.SwipeAction
import aktual.core.ui.SwipeToReveal
import aktual.core.ui.contrastingTextColor
import aktual.theme.Colors
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.compose.ui.util.fastForEach
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.toImmutableList

@Composable
internal fun DashboardItem(
  item: DashboardItem,
  isPinned: Boolean,
  observer: DashboardItemObserver,
  isOpen: Boolean,
  onOpenChange: (Boolean) -> Unit,
  onAction: OnAction<Action>,
  modifier: Modifier = Modifier,
  isEditing: Boolean = false,
  isGrid: Boolean = false,
  canPin: Boolean = LocalCanPinReports.current,
  customReportNames: ImmutableMap<CustomReportId, String> = LocalCustomReportNames.current,
) {
  val flow = remember(item) { observer(item) }
  val chartData by flow.collectAsStateWithLifecycle(initialValue = null)

  ProvideMatchedNumber(item.id, LocalMatchedNumberSizes.current) {
    DashboardItem(
      item = item,
      chartData = chartData,
      isPinned = isPinned,
      isOpen = isOpen,
      onOpenChange = onOpenChange,
      onAction = onAction,
      modifier = modifier,
      isEditing = isEditing,
      isGrid = isGrid,
      canPin = canPin,
      customReportNames = customReportNames,
    )
  }
}

@Composable
private fun DashboardItem(
  item: DashboardItem,
  chartData: ChartData?,
  isPinned: Boolean,
  isOpen: Boolean,
  onOpenChange: (Boolean) -> Unit,
  onAction: OnAction<Action>,
  modifier: Modifier = Modifier,
  isEditing: Boolean = false,
  isGrid: Boolean = false,
  canPin: Boolean = LocalCanPinReports.current,
  customReportNames: ImmutableMap<CustomReportId, String> = LocalCustomReportNames.current,
) {
  var showRenameDialog by remember { mutableStateOf(false) }
  var showDeleteDialog by remember { mutableStateOf(false) }
  val actions = remember(item, isPinned, canPin) { item.cardActions(isPinned, canPin) }

  fun onCardAction(action: ReportCardAction) {
    when (action) {
      ReportCardAction.Pin -> {
        onOpenChange(false)
        onAction(Action.Pin(item.id))
      }
      Unpin -> {
        onOpenChange(false)
        onAction(Action.Unpin(item.id))
      }
      Rename -> showRenameDialog = true
      Delete -> showDeleteDialog = true
    }
  }

  // The chart stays loaded while editing, so the card doesn't reload when editing starts or stops.
  // The Box keeps the modifier on one node, so a drag gesture survives editing starting
  Box(modifier = modifier) {
    when {
      isEditing ->
        EditingReportCard(chartData = chartData, onAction = onAction, fillHeight = isGrid)
      isGrid ->
        MenuReportCard(
          item = item,
          chartData = chartData,
          actions = actions,
          onCardAction = ::onCardAction,
          onAction = onAction,
          modifier = Modifier.fillMaxSize(),
        )
      else ->
        SwipeableReportCard(
          item = item,
          chartData = chartData,
          actions = actions,
          isOpen = isOpen,
          onOpenChange = onOpenChange,
          onCardAction = ::onCardAction,
          onAction = onAction,
        )
    }
  }

  if (showRenameDialog) {
    NameDialog(
      title = Strings.reportsDashboardRenameReport,
      placeholder = Strings.reportsDashboardReportName,
      confirmText = Strings.commonSave,
      initialName = item.name.orEmpty(),
      error = { name ->
        val meta = item.meta as? CustomReportMeta
        val taken = meta != null && customReportNames.any { [id, n] -> n == name && id != meta.id }
        if (taken) Strings.reportsCustomEditorNameTaken else null
      },
      onConfirm = { name ->
        showRenameDialog = false
        onOpenChange(false)
        onAction(Action.Rename(item, name))
      },
      onDismiss = { showRenameDialog = false },
    )
  }

  if (showDeleteDialog) {
    AktualAlertDialog(onDismissRequest = { showDeleteDialog = false }) {
      DeleteReportDialogContent(
        name = item.name,
        onConfirm = {
          showDeleteDialog = false
          onOpenChange(false)
          onAction(Action.Delete(item.id))
        },
        onDismiss = { showDeleteDialog = false },
        onDeleteReport =
          if (item.hasSavedReport(chartData)) {
            {
              showDeleteDialog = false
              onOpenChange(false)
              onAction(Action.DeleteSavedReport(item))
            }
          } else {
            null
          },
      )
    }
  }
}

// Swiping still works while loading, so a chart that never loads can be deleted
@Composable
private fun SwipeableReportCard(
  item: DashboardItem,
  chartData: ChartData?,
  actions: ImmutableList<ReportCardAction>,
  isOpen: Boolean,
  onOpenChange: (Boolean) -> Unit,
  onCardAction: (ReportCardAction) -> Unit,
  onAction: OnAction<Action>,
  modifier: Modifier = Modifier,
) {
  val colors = colors
  val texts = actions.map { it.text() }
  val currentOnCardAction by rememberUpdatedState(onCardAction)
  val swipeActions =
    remember(actions, colors, texts) {
      actions
        .mapIndexed { i, action ->
          val [background, foreground] = action.swipeColors(colors)
          SwipeAction(
            text = texts[i],
            icon = action.icon,
            background = background,
            foreground = foreground,
            onClick = { currentOnCardAction(action) },
          )
        }
        .toImmutableList()
    }

  SwipeToReveal(
    actions = swipeActions,
    isOpen = isOpen,
    onOpenChange = onOpenChange,
    modifier = modifier,
  ) {
    ReportCard(
      chartData = chartData,
      onClick = {
        when {
          isOpen -> onOpenChange(false)
          chartData != null -> onAction(Action.OpenItem(item.id))
        }
      },
      onAction = onAction,
      fillHeight = false,
    )
  }
}

// Opens a menu of the card's actions where it was right-clicked or long-pressed. Like swiping, this
// works while loading
@Composable
private fun MenuReportCard(
  item: DashboardItem,
  chartData: ChartData?,
  actions: ImmutableList<ReportCardAction>,
  onCardAction: (ReportCardAction) -> Unit,
  onAction: OnAction<Action>,
  modifier: Modifier = Modifier,
) {
  var isMenuOpen by remember { mutableStateOf(false) }
  var pressPosition by remember { mutableStateOf(IntOffset.Zero) }

  Box(
    modifier =
      modifier.menuPress(
        onPress = { pressPosition = it.round() },
        onSecondaryPress = { isMenuOpen = true },
      ),
  ) {
    ReportCard(
      chartData = chartData,
      onClick = { if (chartData != null) onAction(Action.OpenItem(item.id)) },
      onLongClick = { isMenuOpen = true },
      onAction = onAction,
      fillHeight = true,
    )

    // Anchors the menu at the press
    Box(modifier = Modifier.offset { pressPosition }) {
      AktualDropdownMenu(expanded = isMenuOpen, onDismissRequest = { isMenuOpen = false }) {
        item.numberSizeMode?.let { mode ->
          NumberSizeMenuItems(
            selected = mode,
            onSelect = { selected ->
              isMenuOpen = false
              onAction(Action.SetNumberSize(item.id, selected))
            },
          )
          HorizontalDivider(color = colors.menuBorder)
        }
        actions.fastForEach { action ->
          AktualDropdownMenuItem(
            text = action.text(),
            leadingIcon = action.icon,
            color = if (action == Delete) colors.errorText else colors.menuItemText,
            onClick = {
              isMenuOpen = false
              onCardAction(action)
            },
          )
        }
      }
    }
  }
}

@Composable
private fun NumberSizeMenuItems(
  selected: SummaryFontSizeMode,
  onSelect: (SummaryFontSizeMode) -> Unit,
) {
  Text(
    modifier = Modifier.padding(MenuDefaults.DropdownMenuItemContentPadding),
    text = Strings.reportsSummaryNumberSize,
    style = typography.labelMedium,
    color = colors.menuItemTextHeader,
  )
  NUMBER_SIZE_MODES.fastForEach { mode ->
    AktualSelectableDropdownMenuItem(
      isSelected = mode == selected,
      text = mode.label(),
      onClick = { onSelect(mode) },
    )
  }
}

// Keeps where the card was last pressed, and opens the menu on a right-click before the card sees
// it
private fun Modifier.menuPress(onPress: (Offset) -> Unit, onSecondaryPress: () -> Unit): Modifier =
  pointerInput(onPress, onSecondaryPress) {
    awaitPointerEventScope {
      while (true) {
        val event = awaitPointerEvent(Initial)
        if (event.type != Press) continue
        event.changes.firstOrNull()?.let { onPress(it.position) }
        if (event.buttons.isSecondaryPressed) {
          event.changes.fastForEach { it.consume() }
          onSecondaryPress()
        }
      }
    }
  }

private enum class ReportCardAction(val icon: ImageVector) {
  Pin(AktualIcons.Pin),
  Unpin(AktualIcons.Pin),
  Rename(AktualIcons.Pencil1),
  Delete(AktualIcons.Trash),
}

// The home page only has room for a few reports, so pinning goes once it's full
private fun DashboardItem.cardActions(
  isPinned: Boolean,
  canPin: Boolean,
): ImmutableList<ReportCardAction> =
  listOfNotNull(
      when {
        isPinned -> Unpin
        canPin -> ReportCardAction.Pin
        else -> null
      },
      ReportCardAction.Rename.takeIf { isRenamable },
      ReportCardAction.Delete,
    )
    .toImmutableList()

@Composable
private fun ReportCardAction.text(): String =
  when (this) {
    ReportCardAction.Pin -> Strings.reportsDashboardPin
    Unpin -> Strings.reportsDashboardUnpin
    Rename -> Strings.commonRename
    Delete -> Strings.commonDelete
  }

private fun ReportCardAction.swipeColors(colors: Colors): Pair<Color, Color> =
  when (this) {
    ReportCardAction.Pin,
    Unpin -> colors.border to colors.tableText
    Rename -> colors.tableRowHeaderBackground to colors.tableRowHeaderText
    Delete -> colors.errorText to colors.errorText.contrastingTextColor(colors.errorBackground)
  }

// Covers the card, so its chart doesn't react while editing
@Composable
private fun EditingReportCard(
  chartData: ChartData?,
  onAction: OnAction<Action>,
  fillHeight: Boolean,
  modifier: Modifier = Modifier,
) =
  Box(modifier = modifier) {
    ReportCard(chartData = chartData, onClick = {}, onAction = onAction, fillHeight = fillHeight)
    Box(modifier = Modifier.matchParentSize().pointerInput(Unit) {})
  }

/** Keep in sync with [ShimmerDashboardItem] */
@Composable
private fun ReportCard(
  chartData: ChartData?,
  onClick: () -> Unit,
  onAction: OnAction<Action>,
  fillHeight: Boolean,
  modifier: Modifier = Modifier,
  onLongClick: (() -> Unit)? = null,
) =
  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .then(if (fillHeight) Modifier.fillMaxHeight() else Modifier.wrapContentHeight())
        .combinedClickable(onLongClick = onLongClick, onClick = onClick),
  ) {
    if (chartData != null) {
      DashboardChart(data = chartData, fillHeight = fillHeight, onAction = onAction)
    } else {
      ShimmerDashboardItem(fillHeight = fillHeight)
    }
  }

@Composable
internal fun DashboardChart(data: ChartData, fillHeight: Boolean, onAction: OnAction<Action>) =
  ReportChart(
    modifier =
      Modifier.dashboardItem(colors)
        .padding(ChartPadding)
        .then(if (fillHeight) Modifier.fillMaxHeight() else Modifier.height(ChartHeight)),
    data = data,
    compact = true,
    onAction = { onAction(Action.Chart(it)) },
  )

// A custom report widget shows a saved report, which can be deleted as well as taken off the
// dashboard. Not once it's already gone
private fun DashboardItem.hasSavedReport(chartData: ChartData?): Boolean =
  meta is CustomReportMeta && (chartData as? UnsupportedData)?.reason != MissingReport

// With [onDeleteReport], the confirm button only removes the widget, and another deletes the saved
// report
@Composable
private fun DeleteReportDialogContent(
  name: String?,
  onConfirm: () -> Unit,
  onDismiss: () -> Unit,
  onDeleteReport: (() -> Unit)? = null,
) =
  AktualAlertDialogContent(
    title =
      if (name.isNullOrBlank()) {
        Strings.reportsDashboardDeleteReportUntitled
      } else {
        Strings.commonDeleteTitle(name)
      },
    highlight = colors.errorText,
    buttons = {
      DialogTextButton(text = Strings.commonCancel, onClick = onDismiss)
      if (onDeleteReport == null) {
        DialogTextButton(
          kind = Destructive,
          text = Strings.commonDelete,
          onClick = onConfirm,
        )
      } else {
        DialogTextButton(text = Strings.reportsDashboardDeleteReportRemove, onClick = onConfirm)
        DialogTextButton(
          kind = Destructive,
          text = Strings.reportsDashboardDeleteReportSaved,
          onClick = onDeleteReport,
        )
      }
    },
    content = {
      if (onDeleteReport != null) Text(Strings.reportsDashboardDeleteReportSavedMessage)
    },
  )

@Preview
@Composable
private fun PreviewReportDashboardItem(
  @PreviewParameter(ReportDashboardItemProvider::class) params: ColorParams<DashboardItemParams>,
) =
  PreviewWithColorParams(params) {
    CompositionLocalProvider(LocalCanPinReports provides true) {
      Column(
        modifier = Modifier.padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        for (isOpen in listOf(false, true)) {
          DashboardItem(
            item = item,
            chartData = chartData,
            isPinned = false,
            isOpen = isOpen,
            onOpenChange = {},
            onAction = {},
          )
        }
      }
    }
  }

@Preview
@Composable
private fun PreviewDeleteReportDialog(
  @PreviewParameter(DeleteReportDialogProvider::class) params: ColorParams<String?>,
) =
  PreviewWithColorParams(params) {
    DeleteReportDialogContent(name = params.data, onConfirm = {}, onDismiss = {})
  }

@Preview
@Composable
private fun PreviewDeleteSavedReportDialog(
  @PreviewParameter(ColorParameters::class) colors: Colors,
) =
  PreviewWithColors(colors) {
    DeleteReportDialogContent(name = null, onConfirm = {}, onDismiss = {}, onDeleteReport = {})
  }

private class DeleteReportDialogProvider : ColorParamsProvider<String?>("Net worth", null)

private data class DashboardItemParams(val item: DashboardItem, val chartData: ChartData?)

private class ReportDashboardItemProvider :
  ColorParamsProvider<DashboardItemParams>(
    DashboardItemParams(PREVIEW_DASHBOARD_ITEM_1, PREVIEW_CASH_FLOW_DATA),
    DashboardItemParams(PREVIEW_DASHBOARD_ITEM_2, PREVIEW_NET_WORTH_DATA),
    DashboardItemParams(PREVIEW_DASHBOARD_ITEM_3, PER_TRANSACTION_DATA),
    DashboardItemParams(PREVIEW_DASHBOARD_ITEM_3, chartData = null),
  )

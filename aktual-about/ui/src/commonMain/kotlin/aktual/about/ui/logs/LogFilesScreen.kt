package aktual.about.ui.logs

import aktual.about.model.LogFile
import aktual.about.vm.logs.LogExportScope
import aktual.about.vm.logs.LogExportScope.Day
import aktual.about.vm.logs.LogFilesState
import aktual.core.icons.AktualIcons
import aktual.core.icons.CheveronRight
import aktual.core.icons.Trash
import aktual.core.icons.material.Description
import aktual.core.icons.material.MaterialIcons
import aktual.core.icons.material.Share
import aktual.core.l10n.Plurals
import aktual.core.l10n.Strings
import aktual.core.model.bytes
import aktual.core.ui.AktualButton
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.AktualTopAppBar
import aktual.core.ui.BottomSpacing
import aktual.core.ui.CardColumn
import aktual.core.ui.Chip
import aktual.core.ui.ChipDefaults
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.ConfirmSheet
import aktual.core.ui.Dimens
import aktual.core.ui.NavBackIconButton
import aktual.core.ui.OnAction
import aktual.core.ui.PortraitPreview
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.RowAction
import aktual.core.ui.RowActionsBox
import aktual.core.ui.RowMenuButtonSpacer
import aktual.core.ui.RowShape
import aktual.core.ui.SearchMessage
import aktual.core.ui.SectionLabel
import aktual.core.ui.ShimmerBlock
import aktual.core.ui.ShimmerLine
import aktual.core.ui.WavyBackground
import aktual.core.ui.card
import aktual.core.ui.contrastingTextColor
import aktual.core.ui.hazedTopBar
import aktual.core.ui.hazedTopBarContent
import aktual.core.ui.hazedTopBarContentPadding
import aktual.core.ui.normalButton
import aktual.core.ui.rememberHazedTopBarState
import aktual.core.ui.scrollbar
import aktual.core.ui.tabular
import aktual.logging.LogFileFormat
import aktual.theme.Colors
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement.spacedBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment.Companion.Bottom
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import com.valentinilk.shimmer.Shimmer
import com.valentinilk.shimmer.rememberShimmer
import com.valentinilk.shimmer.shimmer
import kotlinx.collections.immutable.persistentListOf
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus

@Composable
internal fun LogFilesScaffold(
  state: LogFilesState,
  canShare: Boolean,
  onAction: OnAction<LogsAction>,
  modifier: Modifier = Modifier,
) {
  var showExport by remember { mutableStateOf(false) }
  var showDeleteAll by remember { mutableStateOf(false) }
  var deletingDay by remember { mutableStateOf<LocalDate?>(null) }
  val hazeState = rememberHazedTopBarState()
  val listState = rememberLazyListState()

  Scaffold(
    modifier = modifier.fillMaxSize(),
    topBar = {
      AktualTopAppBar(
        modifier = Modifier.hazedTopBar(hazeState, listState),
        scrollBehavior = hazeState.scrollBehavior,
        navigationIcon = { NavBackIconButton { onAction(NavBack) } },
        title = { Text(text = Strings.commonLogs, maxLines = 1, overflow = Ellipsis) },
      )
    },
    bottomBar = {
      if (state is Loaded) {
        LogFilesBottomBar(onDelete = { showDeleteAll = true }, onExport = { showExport = true })
      }
    },
  ) { innerPadding ->
    Box(modifier = Modifier.fillMaxSize()) {
      WavyBackground()
      Box(modifier = Modifier.hazedTopBarContent(hazeState, innerPadding)) {
        val contentPadding = hazedTopBarContentPadding(hazeState, innerPadding)
        when (state) {
          Loading -> ShimmerLogFiles(contentPadding)
          Empty -> SearchMessage(text = Strings.logsEmpty, icon = MaterialIcons.Description)
          is Loaded ->
            LogFilesList(
              state = state,
              contentPadding = contentPadding,
              listState = listState,
              onDelete = { deletingDay = it },
              onAction = onAction,
            )
        }
      }
    }
  }

  if (showExport && state is Loaded) {
    LogExportSheet(
      scopes = persistentListOf<LogExportScope>(Day(state.today), LastWeek, All),
      today = state.today,
      canShare = canShare,
      onExport = { scope, target -> onAction(Export(scope, target)) },
      onDismiss = { showExport = false },
    )
  }

  if (showDeleteAll) {
    ConfirmSheet(
      title = Strings.logsDeleteTitle,
      message = Strings.logsDeleteMessage,
      confirmText = Strings.commonDelete,
      onConfirm = { onAction(DeleteAll) },
      onDismiss = { showDeleteAll = false },
    )
  }

  val day = deletingDay
  if (day != null && state is Loaded) {
    ConfirmSheet(
      title = Strings.logsDeleteDayTitle(day.dayLabel(state.today)),
      message = Strings.logsDeleteDayMessage,
      confirmText = Strings.commonDelete,
      onConfirm = { onAction(DeleteDay(day)) },
      onDismiss = { deletingDay = null },
    )
  }
}

@Composable
private fun LogFilesList(
  state: LogFilesState.Loaded,
  contentPadding: PaddingValues,
  listState: LazyListState,
  onDelete: (LocalDate) -> Unit,
  onAction: OnAction<LogsAction>,
) {
  // Only one row may be swiped open at a time
  var openDate by remember { mutableStateOf<LocalDate?>(null) }

  LazyColumn(
    modifier =
      Modifier.fillMaxSize()
        .padding(horizontal = Dimens.Large)
        .scrollbar(listState, contentPadding),
    state = listState,
    contentPadding = contentPadding,
    verticalArrangement = spacedBy(Dimens.Medium),
  ) {
    item { LogFilesSummary(state, Modifier.padding(vertical = Dimens.Huge)) }

    item { LogFilesDailyHeader() }

    items(state.files, key = { it.date.toString() }) { file ->
      SwipeableLogFileItem(
        modifier = Modifier.animateItem(),
        file = file,
        today = state.today,
        isOpen = openDate == file.date,
        onOpenChange = { open ->
          openDate =
            when {
              open -> file.date
              openDate == file.date -> null
              else -> openDate
            }
        },
        onClick = { onAction(OpenDay(file.date)) },
        onDelete = { onDelete(file.date) },
      )
    }
  }
}

/** Keep in sync with [ShimmerLogFilesSummary] */
@Composable
private fun LogFilesSummary(state: LogFilesState.Loaded, modifier: Modifier = Modifier) =
  CardColumn(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = spacedBy(Dimens.Medium),
  ) {
    Text(
      text = Strings.commonStoredOnDevice,
      style = typography.labelMedium,
      color = colors.textSecondary,
    )
    Row(verticalAlignment = Bottom, horizontalArrangement = spacedBy(Dimens.Large)) {
      val count = state.files.size
      Text(
        text = Plurals.logsSummaryFiles(count, count),
        style = typography.headlineMedium,
      )
      Text(
        text = state.totalSize.toString(),
        style = typography.bodyMedium,
        color = colors.textSecondary,
      )
    }
    Text(
      text = Strings.logsSummaryRetention,
      style = typography.labelMedium,
      color = colors.textTertiary,
    )
  }

@Composable
private fun SwipeableLogFileItem(
  file: LogFile,
  today: LocalDate,
  isOpen: Boolean,
  onOpenChange: (Boolean) -> Unit,
  onClick: () -> Unit,
  onDelete: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val deleteBackground = colors.errorText
  RowActionsBox(
    name = file.date.dayLabel(today),
    actions =
      persistentListOf(
        RowAction(
          text = Strings.commonDelete,
          icon = AktualIcons.Trash,
          background = deleteBackground,
          foreground = deleteBackground.contrastingTextColor(),
          isDestructive = true,
          onClick = {
            onOpenChange(false)
            onDelete()
          },
        ),
      ),
    isOpen = isOpen,
    onOpenChange = onOpenChange,
    modifier = modifier,
    shape = RowShape,
  ) { menuButton ->
    LogFileItem(file, today, onClick, menuButton = menuButton)
  }
}

/** Keep in sync with [ShimmerLogFileItem] */
@Composable
private fun LogFileItem(
  file: LogFile,
  today: LocalDate,
  onClick: () -> Unit,
  menuButton: @Composable () -> Unit,
  modifier: Modifier = Modifier,
) =
  Row(
    modifier = modifier.logFileRow(colors, onClick),
    verticalAlignment = CenterVertically,
    horizontalArrangement = spacedBy(Dimens.VeryLarge),
  ) {
    Icon(
      imageVector = MaterialIcons.Description,
      contentDescription = null,
      tint = colors.textSecondary,
    )

    Column(modifier = Modifier.weight(1f), verticalArrangement = spacedBy(2.dp)) {
      Text(
        text = file.date.dayLabel(today),
        style = typography.bodyMedium,
        color = colors.tableText,
      )
      Row(horizontalArrangement = spacedBy(Dimens.Large)) {
        Text(
          text = LogFileFormat.fileName(file.date),
          style = typography.labelSmall.tabular(),
          color = colors.textSecondary,
        )
        Text(
          text = file.size.toString(),
          style = typography.labelSmall.tabular(),
          color = colors.textTertiary,
        )
      }
    }

    if (file.errorCount > 0) {
      Chip(
        text = Plurals.logsErrors(file.errorCount, file.errorCount),
        colors = ChipDefaults.colors(colors.errorBackground, colors.errorText),
        size = Small,
        textStyle = typography.labelSmall,
      )
    }

    Icon(
      imageVector = AktualIcons.CheveronRight,
      contentDescription = null,
      tint = colors.textTertiary,
    )

    menuButton()
  }

@Composable private fun LogFilesDailyHeader() = SectionLabel(Strings.logsDailyHeader)

@Composable
private fun ShimmerLogFiles(contentPadding: PaddingValues) {
  val shimmer = rememberShimmer(Window)
  Column(
    modifier = Modifier.fillMaxSize().padding(contentPadding).padding(horizontal = Dimens.Large),
    verticalArrangement = spacedBy(Dimens.Medium),
  ) {
    ShimmerLogFilesSummary(shimmer, Modifier.padding(vertical = Dimens.Huge))
    LogFilesDailyHeader()
    repeat(times = 6) { ShimmerLogFileItem(shimmer) }
  }
}

/** Keep in sync with [LogFilesSummary] */
@Composable
private fun ShimmerLogFilesSummary(shimmer: Shimmer, modifier: Modifier = Modifier) =
  Column(
    modifier = modifier.fillMaxWidth().card(colors).padding(Dimens.VeryLarge).shimmer(shimmer),
    verticalArrangement = spacedBy(Dimens.Medium),
  ) {
    ShimmerLine(typography.labelMedium, Modifier.fillMaxWidth(fraction = 0.3f))
    Row(verticalAlignment = Bottom, horizontalArrangement = spacedBy(Dimens.Large)) {
      ShimmerLine(typography.headlineMedium, Modifier.width(ShimmerCountWidth))
      ShimmerLine(typography.bodyMedium, Modifier.width(ShimmerSizeWidth))
    }
    ShimmerLine(typography.labelMedium, Modifier.fillMaxWidth(fraction = 0.4f))
  }

/** Keep in sync with [LogFileItem] */
@Composable
private fun ShimmerLogFileItem(shimmer: Shimmer) =
  Row(
    modifier = Modifier.logFileRow(colors).shimmer(shimmer),
    verticalAlignment = CenterVertically,
    horizontalArrangement = spacedBy(Dimens.VeryLarge),
  ) {
    ShimmerBlock(Modifier.size(ShimmerIconSize))
    Column(modifier = Modifier.weight(1f), verticalArrangement = spacedBy(2.dp)) {
      ShimmerLine(typography.bodyMedium, Modifier.fillMaxWidth(fraction = 0.3f))
      ShimmerLine(
        typography.labelSmall,
        Modifier.fillMaxWidth(fraction = 0.6f),
      )
    }
    ShimmerBlock(Modifier.size(ShimmerIconSize))
    RowMenuButtonSpacer()
  }

private fun Modifier.logFileRow(colors: Colors, onClick: (() -> Unit)? = null) =
  fillMaxWidth()
    .heightIn(min = 56.dp)
    .normalButton(colors, RowShape)
    .then(if (onClick == null) Modifier else Modifier.clickable(onClick = onClick))
    .padding(
      start = Dimens.VeryLarge,
      end = Dimens.Medium,
      top = Dimens.Large,
      bottom = Dimens.Large,
    )

@Composable
private fun LogFilesBottomBar(onDelete: () -> Unit, onExport: () -> Unit) =
  Column(modifier = Modifier.fillMaxWidth().background(colors.cardBackground)) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(Dimens.Large),
      horizontalArrangement = spacedBy(Dimens.Large),
    ) {
      AktualButton(
        modifier = Modifier.weight(1f),
        text = Strings.commonDeleteAll,
        kind = Destructive,
        variant = Secondary,
        onClick = onDelete,
      )
      AktualButton(
        modifier = Modifier.weight(2f),
        text = Strings.commonExport,
        onClick = onExport,
        icon = MaterialIcons.Share,
      )
    }
    BottomSpacing()
  }

@PortraitPreview
@Composable
private fun PreviewLogFiles(
  @PreviewParameter(LogFilesProvider::class) params: ColorParams<LogFilesState>,
) =
  PreviewWithColorParams(params) {
    LogFilesScaffold(state = this, canShare = true, onAction = {})
  }

private val ShimmerCountWidth = 80.dp
private val ShimmerSizeWidth = 40.dp
private val ShimmerIconSize = 24.dp

private val PREVIEW_TODAY = LocalDate(2026, 10, 18)

private class LogFilesProvider :
  ColorParamsProvider<LogFilesState>(
    "Loaded" to
      LogFilesState.Loaded(
        files =
          persistentListOf(
            LogFile(PREVIEW_TODAY, 612_000.bytes, errorCount = 3),
            LogFile(PREVIEW_TODAY - DatePeriod(days = 1), 1_100_000.bytes, errorCount = 0),
            LogFile(PREVIEW_TODAY - DatePeriod(days = 3), 388_000.bytes, errorCount = 1),
          ),
        totalSize = 2_100_000.bytes,
        today = PREVIEW_TODAY,
      ),
    "Empty" to Empty,
    "Loading" to Loading,
  )

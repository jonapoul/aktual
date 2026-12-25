package aktual.crashes.ui

import aktual.core.icons.AktualIcons
import aktual.core.icons.AlertTriangle
import aktual.core.icons.CheckCircle1
import aktual.core.icons.CheveronRight
import aktual.core.icons.Trash
import aktual.core.l10n.Plurals
import aktual.core.l10n.Strings
import aktual.core.model.CrashFile
import aktual.core.nav.BackNavigator
import aktual.core.nav.CrashReportNavigator
import aktual.core.ui.AktualButton
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.AktualTopAppBar
import aktual.core.ui.BottomSpacing
import aktual.core.ui.CardColumn
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.ConfirmSheet
import aktual.core.ui.Dimens
import aktual.core.ui.LimitedWidthBox
import aktual.core.ui.ListMaxWidth
import aktual.core.ui.NavBackIconButton
import aktual.core.ui.OnAction
import aktual.core.ui.PortraitPreview
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.RowAction
import aktual.core.ui.RowActionsBox
import aktual.core.ui.RowMenuButtonSpacer
import aktual.core.ui.RowShape
import aktual.core.ui.SearchMessage
import aktual.core.ui.ShimmerBlock
import aktual.core.ui.ShimmerLine
import aktual.core.ui.WavyBackground
import aktual.core.ui.card
import aktual.core.ui.contrastingTextColor
import aktual.core.ui.hazedTopBar
import aktual.core.ui.hazedTopBarContent
import aktual.core.ui.hazedTopBarContentPadding
import aktual.core.ui.limitContentWidth
import aktual.core.ui.normalButton
import aktual.core.ui.rememberHazedTopBarState
import aktual.core.ui.scrollbar
import aktual.core.ui.tabular
import aktual.crashes.vm.CrashReportsState
import aktual.crashes.vm.CrashReportsViewModel
import aktual.logging.CrashReport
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
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.valentinilk.shimmer.Shimmer
import com.valentinilk.shimmer.rememberShimmer
import com.valentinilk.shimmer.shimmer
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.collections.immutable.persistentListOf

@Composable
fun CrashReportsScreen(
  back: BackNavigator,
  toReport: CrashReportNavigator,
  viewModel: CrashReportsViewModel = metroViewModel(),
) {
  val state by viewModel.state.collectAsStateWithLifecycle()

  // Picks up reports deleted from the detail screen
  LifecycleResumeEffect(viewModel) {
    viewModel.load()
    onPauseOrDispose {}
  }

  CrashReportsScaffold(
    state = state,
    onAction = { action ->
      when (action) {
        NavBack -> back()
        is Open -> toReport(action.file)
        is Delete -> viewModel.delete(action.file)
        DeleteAll -> viewModel.deleteAll()
        is Export,
        ReportIssue -> Unit
      }
    },
  )
}

@Composable
internal fun CrashReportsScaffold(
  state: CrashReportsState,
  onAction: OnAction<CrashesAction>,
  modifier: Modifier = Modifier,
) {
  var showDeleteAll by remember { mutableStateOf(false) }
  var deletingFile by remember { mutableStateOf<CrashFile?>(null) }
  val hazeState = rememberHazedTopBarState()
  val listState = rememberLazyListState()

  Scaffold(
    modifier = modifier.fillMaxSize(),
    topBar = {
      AktualTopAppBar(
        modifier = Modifier.hazedTopBar(hazeState, listState),
        scrollBehavior = hazeState.scrollBehavior,
        navigationIcon = { NavBackIconButton { onAction(NavBack) } },
        title = { Text(text = Strings.crashesToolbar, maxLines = 1, overflow = Ellipsis) },
      )
    },
    bottomBar = {
      if (state is Loaded) {
        Column(modifier = Modifier.fillMaxWidth().background(colors.cardBackground)) {
          AktualButton(
            modifier =
              Modifier.fillMaxWidth()
                .padding(horizontal = Dimens.Large, vertical = Dimens.VeryLarge),
            text = Strings.commonDeleteAll,
            kind = Destructive,
            onClick = { showDeleteAll = true },
          )
          BottomSpacing()
        }
      }
    },
  ) { innerPadding ->
    Box(modifier = Modifier.fillMaxSize()) {
      WavyBackground()
      Box(modifier = Modifier.hazedTopBarContent(hazeState, innerPadding)) {
        val contentPadding = hazedTopBarContentPadding(hazeState, innerPadding)
        when (state) {
          Loading -> ShimmerCrashReports(contentPadding)
          Empty -> SearchMessage(text = Strings.crashesEmpty, icon = AktualIcons.CheckCircle1)
          is Loaded ->
            CrashReportsList(
              state = state,
              contentPadding = contentPadding,
              listState = listState,
              onDelete = { deletingFile = it },
              onAction = onAction,
            )
        }
      }
    }
  }

  if (showDeleteAll) {
    ConfirmSheet(
      title = Strings.crashesDeleteAllTitle,
      message = Strings.crashesDeleteAllMessage,
      confirmText = Strings.commonDelete,
      onConfirm = { onAction(DeleteAll) },
      onDismiss = { showDeleteAll = false },
    )
  }

  deletingFile?.let { file ->
    ConfirmSheet(
      title = Strings.crashesDeleteTitle,
      message = Strings.crashesDeleteMessage,
      confirmText = Strings.commonDelete,
      onConfirm = { onAction(Delete(file)) },
      onDismiss = { deletingFile = null },
    )
  }
}

@Composable
private fun CrashReportsList(
  state: CrashReportsState.Loaded,
  contentPadding: PaddingValues,
  listState: LazyListState,
  onDelete: (CrashFile) -> Unit,
  onAction: OnAction<CrashesAction>,
) {
  // Only one row may be swiped open at a time
  var openFile by remember { mutableStateOf<CrashFile?>(null) }

  LimitedWidthBox(modifier = Modifier.fillMaxSize(), contentPadding = contentPadding) { padding ->
    LazyColumn(
      modifier =
        Modifier.fillMaxSize()
          .padding(horizontal = Dimens.Large)
          .scrollbar(listState, contentPadding),
      state = listState,
      contentPadding = padding,
      verticalArrangement = spacedBy(Dimens.Medium),
    ) {
      item { CrashReportsSummary(state.reports.size, Modifier.padding(vertical = Dimens.Huge)) }

      items(state.reports, key = { it.file.name }) { report ->
        val deleteBackground = colors.errorText
        RowActionsBox(
          name = report.exceptionName,
          modifier = Modifier.animateItem(),
          actions =
            persistentListOf(
              RowAction(
                text = Strings.commonDelete,
                icon = AktualIcons.Trash,
                background = deleteBackground,
                foreground = deleteBackground.contrastingTextColor(),
                isDestructive = true,
                onClick = {
                  openFile = null
                  onDelete(report.file)
                },
              ),
            ),
          isOpen = openFile == report.file,
          onOpenChange = { open ->
            openFile =
              when {
                open -> report.file
                openFile == report.file -> null
                else -> openFile
              }
          },
          shape = RowShape,
        ) { menuButton ->
          CrashReportItem(
            report = report,
            onClick = { onAction(Open(report.file)) },
            menuButton = menuButton,
          )
        }
      }
    }
  }
}

@Composable
private fun CrashReportsSummary(count: Int, modifier: Modifier = Modifier) =
  CardColumn(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = spacedBy(Dimens.Medium),
  ) {
    Text(
      text = Strings.commonStoredOnDevice,
      style = typography.labelMedium,
      color = colors.textSecondary,
    )
    Text(
      text = Plurals.crashesSummaryCount(count, count),
      style = typography.headlineMedium,
    )
    Text(
      text = Strings.crashesSummaryRetention,
      style = typography.labelMedium,
      color = colors.textTertiary,
    )
  }

/** Keep in sync with [ShimmerCrashReportItem] */
@Composable
private fun CrashReportItem(
  report: CrashReport,
  onClick: () -> Unit,
  menuButton: @Composable () -> Unit,
  modifier: Modifier = Modifier,
) =
  Row(
    modifier = modifier.crashRow(colors, onClick),
    verticalAlignment = CenterVertically,
    horizontalArrangement = spacedBy(Dimens.VeryLarge),
  ) {
    Icon(
      imageVector = AktualIcons.AlertTriangle,
      contentDescription = null,
      tint = colors.errorText,
    )

    Column(modifier = Modifier.weight(1f), verticalArrangement = spacedBy(2.dp)) {
      Text(
        text = report.exceptionName,
        style = typography.bodyMedium,
        color = colors.tableText,
        maxLines = 1,
        overflow = Ellipsis,
      )
      Text(
        text = report.summary.substringAfter(": ", missingDelimiterValue = ""),
        style = typography.labelSmall,
        color = colors.textSecondary,
        maxLines = 2,
        overflow = Ellipsis,
      )
      Row(horizontalArrangement = spacedBy(Dimens.Large)) {
        Text(
          text = report.timeLabel(),
          style = typography.labelSmall.tabular(),
          color = colors.textTertiary,
        )
        Text(
          text = report.version,
          style = typography.labelSmall,
          color = colors.textTertiary,
        )
      }
    }

    Icon(
      imageVector = AktualIcons.CheveronRight,
      contentDescription = null,
      tint = colors.textTertiary,
    )

    menuButton()
  }

private fun Modifier.crashRow(colors: Colors, onClick: (() -> Unit)? = null) =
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
private fun ShimmerCrashReports(contentPadding: PaddingValues) {
  val shimmer = rememberShimmer(Window)
  Column(
    modifier =
      Modifier.fillMaxSize()
        .limitContentWidth(ListMaxWidth)
        .padding(contentPadding)
        .padding(horizontal = Dimens.Large),
    verticalArrangement = spacedBy(Dimens.Medium),
  ) {
    ShimmerCrashReportsSummary(shimmer, Modifier.padding(vertical = Dimens.Huge))
    repeat(times = 4) { ShimmerCrashReportItem(shimmer) }
  }
}

/** Keep in sync with [CrashReportsSummary] */
@Composable
private fun ShimmerCrashReportsSummary(shimmer: Shimmer, modifier: Modifier = Modifier) =
  Column(
    modifier = modifier.fillMaxWidth().card(colors).padding(Dimens.VeryLarge).shimmer(shimmer),
    verticalArrangement = spacedBy(Dimens.Medium),
  ) {
    ShimmerLine(typography.labelMedium, Modifier.fillMaxWidth(fraction = 0.3f))
    ShimmerLine(typography.headlineMedium, Modifier.fillMaxWidth(fraction = 0.4f))
    ShimmerLine(typography.labelMedium, Modifier.fillMaxWidth(fraction = 0.5f))
  }

/** Keep in sync with [CrashReportItem] */
@Composable
private fun ShimmerCrashReportItem(shimmer: Shimmer) =
  Row(
    modifier = Modifier.crashRow(colors).shimmer(shimmer),
    verticalAlignment = CenterVertically,
    horizontalArrangement = spacedBy(Dimens.VeryLarge),
  ) {
    ShimmerBlock(Modifier.size(IconSize))
    Column(modifier = Modifier.weight(1f), verticalArrangement = spacedBy(2.dp)) {
      ShimmerLine(typography.bodyMedium, Modifier.fillMaxWidth(fraction = 0.5f))
      ShimmerLine(typography.labelSmall, Modifier.fillMaxWidth(fraction = 0.8f))
      ShimmerLine(typography.labelSmall, Modifier.fillMaxWidth(fraction = 0.4f))
    }
    ShimmerBlock(Modifier.size(IconSize))
    RowMenuButtonSpacer()
  }

private val IconSize = 24.dp

@PortraitPreview
@Composable
private fun PreviewCrashReports(
  @PreviewParameter(CrashReportsProvider::class) params: ColorParams<CrashReportsState>,
) = PreviewWithColorParams(params) { CrashReportsScaffold(state = this, onAction = {}) }

private class CrashReportsProvider :
  ColorParamsProvider<CrashReportsState>(
    "Loaded" to
      CrashReportsState.Loaded(
        persistentListOf(
          PREVIEW_REPORT,
          PREVIEW_REPORT.copy(
            file = CrashFile("crash-20261012-091500-000.txt"),
            stackTrace = "java.lang.NullPointerException\n\tat aktual.Foo.bar(Foo.kt:1)",
          ),
        ),
      ),
    "Empty" to Empty,
    "Loading" to Loading,
  )

package aktual.apilog.ui

import aktual.apilog.vm.ApiStatsState
import aktual.apilog.vm.ApiStatsViewModel
import aktual.apilog.vm.EndpointStatsItem
import aktual.apilog.vm.StatsRange
import aktual.apilog.vm.StatsSort
import aktual.core.icons.AktualIcons
import aktual.core.icons.ArrowThickDown
import aktual.core.icons.ArrowThickUp
import aktual.core.icons.Reports
import aktual.core.l10n.Strings
import aktual.core.model.bytes
import aktual.core.nav.ApiCallsNavigator
import aktual.core.nav.BackNavigator
import aktual.core.ui.AktualSlidingToggleButton
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.AktualTopAppBar
import aktual.core.ui.AnimatedFlowRow
import aktual.core.ui.BottomSpacing
import aktual.core.ui.Chip
import aktual.core.ui.ChipDefaults
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.Dimens
import aktual.core.ui.LimitedWidthBox
import aktual.core.ui.NavBackIconButton
import aktual.core.ui.OnAction
import aktual.core.ui.PortraitPreview
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.RowShape
import aktual.core.ui.SearchMessage
import aktual.core.ui.SectionLabel
import aktual.core.ui.WavyBackground
import aktual.core.ui.hazedTopBar
import aktual.core.ui.hazedTopBarContent
import aktual.core.ui.hazedTopBarContentPadding
import aktual.core.ui.normalButton
import aktual.core.ui.rememberHazedTopBarState
import aktual.core.ui.scrollbar
import aktual.core.ui.tabular
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement.spacedBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow.Companion.Ellipsis
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.LocalDateTime

@Composable
fun ApiStatsScreen(
  back: BackNavigator,
  toCalls: ApiCallsNavigator,
  viewModel: ApiStatsViewModel = metroViewModel(),
) {
  val state by viewModel.state.collectAsStateWithLifecycle()
  ApiStatsScaffold(
    state = state,
    onAction = { action ->
      when (action) {
        NavBack -> back()
        is SetRange -> viewModel.setRange(action.range)
        is SortBy -> viewModel.sortBy(action.sort)
        is OpenEndpoint -> toCalls(action.client.name, action.endpoint)
      }
    },
  )
}

@Composable
internal fun ApiStatsScaffold(
  state: ApiStatsState,
  onAction: OnAction<ApiStatsAction>,
  modifier: Modifier = Modifier,
) {
  val hazeState = rememberHazedTopBarState()
  val listState = rememberLazyListState()

  Scaffold(
    modifier = modifier.fillMaxSize(),
    topBar = {
      AktualTopAppBar(
        modifier = Modifier.hazedTopBar(hazeState, listState),
        scrollBehavior = hazeState.scrollBehavior,
        navigationIcon = { NavBackIconButton { onAction(NavBack) } },
        title = { Text(text = Strings.apiStatsToolbar, maxLines = 1, overflow = Ellipsis) },
      )
    },
  ) { innerPadding ->
    Box(modifier = Modifier.fillMaxSize()) {
      WavyBackground()
      Box(modifier = Modifier.hazedTopBarContent(hazeState, innerPadding)) {
        when (state) {
          Loading -> Unit
          is Loaded ->
            ApiStatsList(
              state = state,
              listState = listState,
              contentPadding = hazedTopBarContentPadding(hazeState, innerPadding),
              onAction = onAction,
            )
        }
      }
    }
  }
}

@Composable
private fun ApiStatsList(
  state: ApiStatsState.Loaded,
  listState: LazyListState,
  contentPadding: PaddingValues,
  onAction: OnAction<ApiStatsAction>,
) {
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
      item {
        AktualSlidingToggleButton(
          modifier = Modifier.padding(top = Dimens.Huge),
          selected = state.range,
          options = remember { StatsRange.entries.toImmutableList() },
          onSelect = { onAction(SetRange(it)) },
          string = { it.label() },
        )
      }

      item { SortChips(state.sort, state.descending, onAction) }

      if (state.endpoints.isEmpty()) {
        item { SearchMessage(text = Strings.apiStatsEmpty, icon = AktualIcons.Reports) }
      }

      items(state.endpoints, key = { "${it.client}|${it.method}|${it.endpoint}" }) { item ->
        EndpointStatsRow(
          item = item,
          onClick = { onAction(OpenEndpoint(item.client, item.endpoint)) },
          modifier = Modifier.animateItem(),
        )
      }

      item { BottomSpacing(Modifier.padding(bottom = Dimens.Huge)) }
    }
  }
}

@Composable
private fun SortChips(sort: StatsSort, descending: Boolean, onAction: OnAction<ApiStatsAction>) =
  Column(verticalArrangement = spacedBy(Dimens.Small)) {
    SectionLabel(Strings.apiStatsSortBy)
    AnimatedFlowRow(modifier = Modifier.fillMaxWidth()) {
      for (option in StatsSort.entries) {
        item(key = option) {
          val isSelected = option == sort
          Chip(
            text = option.label(),
            colors = ChipDefaults.selectableColors(isSelected = isSelected),
            trailingIcon =
              when {
                !isSelected -> null
                descending -> AktualIcons.ArrowThickDown
                else -> AktualIcons.ArrowThickUp
              },
            trailingIconDescription =
              when {
                !isSelected -> null
                descending -> Strings.apiStatsDescending
                else -> Strings.apiStatsAscending
              },
            onClick = { onAction(SortBy(option)) },
          )
        }
      }
    }
  }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EndpointStatsRow(
  item: EndpointStatsItem,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) =
  Column(
    modifier =
      modifier
        .fillMaxWidth()
        .normalButton(colors, RowShape)
        .clickable(onClick = onClick)
        .padding(horizontal = Dimens.VeryLarge, vertical = Dimens.Large),
    verticalArrangement = spacedBy(Dimens.Medium),
  ) {
    Column(verticalArrangement = spacedBy(2.dp)) {
      Text(
        text = "${item.method} ${item.endpoint}",
        style = typography.bodyMedium,
        color = colors.tableText,
        maxLines = 2,
        overflow = Ellipsis,
      )
      Text(text = item.client.label(), style = typography.labelSmall, color = colors.textSecondary)
    }

    FlowRow(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = spacedBy(Dimens.VeryLarge),
      verticalArrangement = spacedBy(Dimens.Medium),
    ) {
      Metric(Strings.apiStatsCalls, item.count.toString())
      Metric(Strings.apiStatsSuccessRate, Strings.apiStatsPercent(item.percent()))
      Metric(Strings.apiStatsMedian, item.medianDuration.label())
      Metric(Strings.apiStatsP95, item.p95Duration.label())
      Metric(Strings.apiStatsMax, item.maxDuration.label())
      Metric(Strings.apiStatsData, item.totalBytes.toString())
      Metric(Strings.apiStatsLastCalled, item.lastCalled.label())
    }
  }

@Composable
private fun Metric(label: String, value: String) =
  Column(modifier = Modifier.widthIn(min = 64.dp), verticalArrangement = spacedBy(2.dp)) {
    Text(text = label, style = typography.labelSmall, color = colors.textTertiary)
    Text(text = value, style = typography.labelMedium.tabular(), color = colors.tableText)
  }

private fun EndpointStatsItem.percent(): Int = (successRate * PERCENT).roundToInt()

private const val PERCENT = 100

@Composable
private fun StatsRange.label(): String =
  when (this) {
    LastHour -> Strings.apiStatsRangeHour
    LastDay -> Strings.apiStatsRangeDay
    AllTime -> Strings.apiStatsRangeAll
  }

@Composable
private fun StatsSort.label(): String =
  when (this) {
    Calls -> Strings.apiStatsCalls
    SuccessRate -> Strings.apiStatsSuccessRate
    Median -> Strings.apiStatsMedian
    P95 -> Strings.apiStatsP95
    Max -> Strings.apiStatsMax
    LastCalled -> Strings.apiStatsLastCalled
    Data -> Strings.apiStatsData
  }

@PortraitPreview
@Composable
private fun PreviewApiStats(
  @PreviewParameter(ApiStatsProvider::class) params: ColorParams<ApiStatsState>,
) = PreviewWithColorParams(params) { ApiStatsScaffold(state = this, onAction = {}) }

private val PreviewStats =
  EndpointStatsItem(
    client = Actual,
    method = "POST",
    endpoint = "/sync/sync",
    count = 142,
    successRate = 0.986f,
    medianDuration = 184.milliseconds,
    p95Duration = 640.milliseconds,
    maxDuration = 2_310.milliseconds,
    lastCalled = LocalDateTime(2026, 12, 20, 14, 30, 12),
    totalBytes = 1_840_000.bytes,
  )

private class ApiStatsProvider :
  ColorParamsProvider<ApiStatsState>(
    "Loaded" to
      ApiStatsState.Loaded(
        endpoints =
          persistentListOf(
            PreviewStats,
            PreviewStats.copy(
              method = "GET",
              endpoint = "/sync/list-user-files",
              count = 12,
              successRate = 1f,
              totalBytes = 24_000.bytes,
            ),
            PreviewStats.copy(
              client = GitHub,
              method = "GET",
              endpoint = "/repos/jonapoul/aktual/releases/latest",
              count = 3,
              successRate = 0.667f,
              totalBytes = 9_000.bytes,
            ),
          ),
        range = AllTime,
        sort = Calls,
        descending = true,
      ),
    "Empty" to
      ApiStatsState.Loaded(
        endpoints = persistentListOf(),
        range = LastHour,
        sort = Calls,
        descending = true,
      ),
  )

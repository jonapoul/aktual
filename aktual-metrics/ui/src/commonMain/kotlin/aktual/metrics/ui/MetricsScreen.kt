package aktual.metrics.ui

import aktual.api.model.metrics.GetMetricsResponse
import aktual.core.icons.AktualIcons
import aktual.core.icons.CloudWarning
import aktual.core.icons.Refresh
import aktual.core.l10n.Strings
import aktual.core.model.GB
import aktual.core.model.MB
import aktual.core.model.TB
import aktual.core.model.bytes
import aktual.core.model.kB
import aktual.core.nav.BackNavigator
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.AktualTopAppBar
import aktual.core.ui.BottomSpacing
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.Dimens
import aktual.core.ui.FailureAction
import aktual.core.ui.FailureScreen
import aktual.core.ui.HazedTopBarSpacing
import aktual.core.ui.NavBackIconButton
import aktual.core.ui.OnAction
import aktual.core.ui.PortraitPreview
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.ShimmerLine
import aktual.core.ui.VerticalSpacer
import aktual.core.ui.WavyBackground
import aktual.core.ui.card
import aktual.core.ui.hazedTopBar
import aktual.core.ui.hazedTopBarContent
import aktual.core.ui.rememberHazedTopBarState
import aktual.core.ui.scrollbar
import aktual.metrics.vm.MetricsState
import aktual.metrics.vm.MetricsViewModel
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment.Companion.CenterHorizontally
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.valentinilk.shimmer.rememberShimmer
import com.valentinilk.shimmer.shimmer
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.delay
import kotlinx.datetime.LocalDate
import kotlinx.datetime.format
import kotlinx.datetime.format.DateTimeComponents
import kotlinx.datetime.format.char

@Composable
fun MetricsScreen(
  back: BackNavigator,
  viewModel: MetricsViewModel = metroViewModel<MetricsViewModel>(),
) {
  val state by viewModel.state.collectAsStateWithLifecycle()

  MetricsScaffold(
    state = state,
    onAction = { action ->
      when (action) {
        NavBack -> back()
        Refresh -> viewModel.refresh()
      }
    },
  )
}

@Composable
internal fun MetricsScaffold(
  state: MetricsState,
  onAction: OnAction<MetricsAction>,
) {
  val hazeState = rememberHazedTopBarState()

  Scaffold(
    topBar = {
      AktualTopAppBar(
        modifier = Modifier.hazedTopBar(hazeState, scrollOffset = { 0f }),
        navigationIcon = { NavBackIconButton { onAction(NavBack) } },
        title = { Text(Strings.metricsToolbar) },
      )
    },
  ) { innerPadding ->
    Box {
      WavyBackground()

      Column(modifier = Modifier.hazedTopBarContent(hazeState, innerPadding)) {
        HazedTopBarSpacing(hazeState, innerPadding)
        PullToRefreshBox(
          modifier = Modifier.padding(8.dp),
          contentAlignment = Center,
          onRefresh = { onAction(Refresh) },
          isRefreshing = state is Loading,
          content = { MetricsContent(state, onAction) },
        )
      }
    }
  }
}

@Composable
private fun MetricsContent(
  state: MetricsState,
  onAction: OnAction<MetricsAction>,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.fillMaxSize(),
    verticalArrangement = Arrangement.Top,
    horizontalAlignment = CenterHorizontally,
  ) {
    when (state) {
      Loading -> LoadingContent()
      Disconnected -> FailureContent(Strings.metricsDisconnected, onAction)
      is Failure -> FailureContent(state.cause, onAction)
      is Success -> SuccessContent(state)
    }

    BottomSpacing()
  }
}

/** Keep in sync with [SuccessContent] */
@Composable
private fun LoadingContent(modifier: Modifier = Modifier) {
  val shimmer = rememberShimmer(Window)
  val dataModifier = Modifier.fillMaxWidth().card(colors).padding(Dimens.VeryLarge).shimmer(shimmer)

  Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(VERTICAL_SPACING)) {
    repeat(times = 2) { LoadingRow(modifier = dataModifier) }

    Column(modifier = dataModifier) {
      ShimmerLine(typography.titleLarge, Modifier.fillMaxWidth(fraction = 0.3f))
      VerticalSpacer(10.dp)
      repeat(times = MEMORY_ROWS) { LoadingRow() }
    }
  }
}

/** Keep in sync with [SuccessContentRow] */
@Composable
private fun LoadingRow(modifier: Modifier = Modifier) {
  Row(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = CenterVertically,
  ) {
    ShimmerLine(typography.bodyLarge, Modifier.fillMaxWidth(fraction = 0.35f))
    ShimmerLine(typography.bodyMedium, Modifier.fillMaxWidth(fraction = 0.3f))
  }
}

@Composable
private fun FailureContent(
  message: String,
  onAction: OnAction<MetricsAction>,
  modifier: Modifier = Modifier,
) {
  FailureScreen(
    modifier = modifier,
    title = Strings.metricsFailure,
    icon = AktualIcons.CloudWarning,
    reason = message,
    action =
      FailureAction(
        text = { Strings.commonRetry },
        onClick = { onAction(Refresh) },
        icon = AktualIcons.Refresh,
      ),
  )
}

/** Keep in sync with [LoadingContent] */
@Composable
private fun SuccessContent(
  state: MetricsState.Success,
  modifier: Modifier = Modifier,
) {
  val lazyListState = rememberLazyListState()
  val dataModifier = Modifier.fillMaxWidth().card(colors).padding(Dimens.VeryLarge)

  LazyColumn(
    modifier = modifier.scrollbar(lazyListState),
    state = lazyListState,
    verticalArrangement = Arrangement.spacedBy(VERTICAL_SPACING),
  ) {
    item {
      SuccessContentRow(
        modifier = dataModifier,
        title = Strings.metricsLastUpdate,
        value = formatted(state.lastUpdate),
      )
    }

    item {
      SuccessContentRow(
        modifier = dataModifier,
        title = Strings.metricsUptime,
        value = formatted(state.uptime),
      )
    }

    item {
      Column(modifier = dataModifier) {
        Text(
          text = Strings.metricsMemory,
          fontWeight = Bold,
          style = typography.titleLarge,
        )

        VerticalSpacer(10.dp)

        with(state.memory) {
          SuccessContentRow(title = Strings.metricsMemoryRss, value = rss.toString())
          SuccessContentRow(title = Strings.metricsMemoryHeapTotal, value = heapTotal.toString())
          SuccessContentRow(title = Strings.metricsMemoryHeapUsed, value = heapUsed.toString())
          SuccessContentRow(title = Strings.metricsMemoryExternal, value = external.toString())
          SuccessContentRow(
            title = Strings.metricsMemoryArrayBuffers,
            value = arrayBuffers.toString(),
          )
        }
      }
    }

    item { BottomSpacing() }
  }
}

@Composable
private fun formatted(duration: Duration): String =
  remember(duration) {
    val d = duration.inWholeDays
    val h = duration.inWholeHours % 24
    val m = duration.inWholeMinutes % 60
    val s = duration.inWholeSeconds % 60
    when {
      d >= 1 -> "${d}d ${h}h ${m}m ${s}s"
      h >= 1 -> "${h}h ${m}m ${s}s"
      m >= 1 -> "${m}m ${s}s"
      s >= 1 -> "${s}s"
      else -> "0s"
    }
  }

private val VERTICAL_SPACING = 8.dp
private const val MEMORY_ROWS = 5

private val TIMESTAMP_FORMAT = DateTimeComponents.Format {
  date(LocalDate.Formats.ISO)
  char(' ')
  hour()
  char(':')
  minute()
  char(':')
  second()
}

// Previews pin it, so the time since the last update doesn't change between renders
private val LocalMetricsClock = staticCompositionLocalOf<Clock> { Clock.System }

@Composable
private fun formatted(instant: Instant): String {
  val timestamp = remember(instant) { instant.format(TIMESTAMP_FORMAT) }
  val clock = LocalMetricsClock.current

  val elapsed by
    produceState(Duration.ZERO, instant) {
      while (true) {
        value = clock.now() - instant
        delay(1.seconds)
      }
    }

  val dt = formatted(elapsed)
  return "$timestamp\n($dt ago)"
}

/** Keep in sync with [LoadingRow] */
@Composable
private fun SuccessContentRow(title: String, value: String, modifier: Modifier = Modifier) {
  Row(modifier = modifier.fillMaxWidth(), verticalAlignment = CenterVertically) {
    Text(
      modifier = Modifier.weight(1f),
      text = title,
      style = typography.bodyLarge,
      fontWeight = Bold,
      textAlign = Start,
    )
    Text(
      modifier = Modifier.weight(1f),
      text = value,
      style = typography.bodyMedium,
      fontWeight = Normal,
      textAlign = End,
    )
  }
}

@PortraitPreview
@Composable
private fun PreviewMetricsScaffold(
  @PreviewParameter(MetricsStateProvider::class) params: ColorParams<MetricsState>,
) =
  PreviewWithColorParams(params) {
    CompositionLocalProvider(LocalMetricsClock provides PreviewClock) {
      MetricsScaffold(state = this, onAction = {})
    }
  }

private object PreviewClock : Clock {
  // A minute after the previews' last update
  override fun now() = Instant.fromEpochMilliseconds(epochMilliseconds = 1765211893825L)
}

@Suppress("MagicNumber")
private class MetricsStateProvider :
  ColorParamsProvider<MetricsState>(
    Loading,
    Disconnected,
    MetricsState.Failure("Something broke"),
    MetricsState.Success(
      memory =
        GetMetricsResponse.Memory(
          rss = 123.bytes,
          heapTotal = 456.kB,
          heapUsed = 789.MB,
          external = 12.GB,
          arrayBuffers = 34.TB,
        ),
      uptime = 123.days + 4.hours + 5.seconds + 678.milliseconds,
      lastUpdate = Instant.fromEpochMilliseconds(1765211833825L), // Mon Dec 08 2025 16:37:13.825
    ),
  )

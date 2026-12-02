package aktual.budget.reports.components

import aktual.test.setPreviewContent
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianChartModel
import com.patrykandpatrick.vico.compose.cartesian.data.LineCartesianLayerModel
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoScrollState
import kotlin.test.Test

class ChartZoomGestureTest {
  private val zoom = ChartZoomState()

  @Test
  fun `Pinching out zooms around the fingers`() = runComposeUiTest {
    // given
    setChart()

    // when spreading two fingers apart around the middle of the chart
    onNodeWithTag(ChartTags.ZoomableChart).performTouchInput {
      down(0, center.copy(x = width * 0.4f))
      down(1, center.copy(x = width * 0.6f))
      moveTo(0, center.copy(x = width * 0.2f))
      moveTo(1, center.copy(x = width * 0.8f))
      up(0)
      up(1)
    }

    // then it's zoomed to a third of the x values, still centred
    assertThat(zoom.range).isEqualTo(3.0..6.0)
  }

  @Test
  fun `Pinching back in zooms out to everything`() = runComposeUiTest {
    setChart()

    onNodeWithTag(ChartTags.ZoomableChart).performTouchInput {
      down(0, center.copy(x = width * 0.4f))
      down(1, center.copy(x = width * 0.6f))
      moveTo(0, center.copy(x = width * 0.2f))
      moveTo(1, center.copy(x = width * 0.8f))
      moveTo(0, center.copy(x = width * 0.45f))
      moveTo(1, center.copy(x = width * 0.55f))
      up(0)
      up(1)
    }

    assertThat(zoom.range).isNull()
  }

  @Test
  fun `Dragging one finger doesn't zoom`() = runComposeUiTest {
    setChart()

    onNodeWithTag(ChartTags.ZoomableChart).performTouchInput {
      down(centerLeft.copy(x = width * 0.3f))
      advanceEventTime(LONG_PRESS_MS)
      moveTo(center.copy(x = width * 0.6f))
      up()
    }

    assertThat(zoom.range).isNull()
  }

  @Test
  fun `Dragging a mouse zooms to the selection`() = runComposeUiTest {
    setChart()

    onNodeWithTag(ChartTags.ZoomableChart).performMouseInput {
      moveTo(centerLeft.copy(x = width * 0.3f))
      press()
      moveTo(center.copy(x = width * 0.6f))
      release()
    }

    assertThat(zoom.range).isEqualTo(3.0..6.0)
  }

  private fun ComposeUiTest.setChart() = setPreviewContent {
    ZoomableChart(state = zoom, enabled = true, modifier = Modifier.size(400.dp)) { chartModifier ->
      CartesianChartHost(
        modifier = chartModifier,
        model = MODEL,
        scrollState = rememberVicoScrollState(scrollEnabled = false),
        chart =
          rememberCartesianChart(
            rememberLineCartesianLayer(),
            decorations = listOf(rememberChartZoomDecoration(zoom)),
          ),
      )
    }
  }

  companion {
    private const val LONG_PRESS_MS = 1_000L

    // x values 0 to 10, evenly spread across the chart's width
    private val MODEL =
      CartesianChartModel(LineCartesianLayerModel.build { series((0..10).toList()) })
  }
}

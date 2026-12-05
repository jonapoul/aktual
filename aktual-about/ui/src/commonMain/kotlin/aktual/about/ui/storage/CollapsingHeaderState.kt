package aktual.about.ui.storage

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalDensity

/**
 * Shrinks the header before the list below it scrolls, and grows it back once the list is scrolled
 * to the top.
 */
@Stable
internal class CollapsingHeaderState(private val rangePx: Float) {
  /** How far the header has shrunk, in pixels */
  var offsetPx by mutableFloatStateOf(0f)
    private set

  /** 0 when fully expanded, 1 when fully collapsed. */
  val fraction: Float
    get() = if (rangePx > 0f) offsetPx / rangePx else 0f

  val connection =
    object : NestedScrollConnection {
      override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset =
        if (available.y < 0f) Offset(x = 0f, y = consume(available.y)) else Zero

      override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource,
      ): Offset = if (available.y > 0f) Offset(x = 0f, y = consume(available.y)) else Zero
    }

  private fun consume(delta: Float): Float {
    val old = offsetPx
    offsetPx = (old - delta).coerceIn(0f, rangePx)
    return old - offsetPx
  }
}

@Composable
internal fun rememberCollapsingHeaderState(): CollapsingHeaderState {
  val rangePx = with(LocalDensity.current) { (ExpandedHeight - CollapsedHeight).toPx() }
  return remember(rangePx) { CollapsingHeaderState(rangePx) }
}

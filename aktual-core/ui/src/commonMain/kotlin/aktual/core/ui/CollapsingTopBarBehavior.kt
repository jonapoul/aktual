package aktual.core.ui

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.DecayAnimationSpec
import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.TopAppBarState
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import kotlinx.coroutines.flow.collectLatest

/**
 * Hides the top bar while its content scrolls down, and shows it again on scrolling back up. Unlike
 * Material's enter-always behavior, the bar can't be dragged by itself, stays put when the content
 * is too short to scroll, and always comes back at the top of the content, even after jumping there
 * without a gesture.
 */
@Stable
class CollapsingTopBarBehavior internal constructor(override val state: TopAppBarState) :
  TopAppBarScrollBehavior {
  private var content by mutableStateOf<Content?>(null)

  // Only turns off dragging the bar itself
  override val isPinned: Boolean = true

  // Settled by settleTarget instead
  override val snapAnimationSpec: AnimationSpec<Float>? = null
  override val flingAnimationSpec: DecayAnimationSpec<Float>? = null

  override val nestedScrollConnection: NestedScrollConnection =
    object : NestedScrollConnection {
      override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        // No limit until a top bar using this behavior has been measured
        if (state.heightOffsetLimit == -Float.MAX_VALUE) return Zero
        if (available.y < 0f && !canCollapse()) return Zero

        val previous = state.heightOffset
        state.heightOffset += available.y
        // If resizing the bar moves the content too, that counts as scrolling it
        val isMoving = content?.movesWithBar?.invoke() != false
        return if (isMoving) Offset(x = 0f, y = state.heightOffset - previous) else Zero
      }
    }

  private fun canCollapse(): Boolean {
    val scrollable = content?.scrollable() ?: return false
    return scrollable.canScrollForward || scrollable.canScrollBackward
  }

  internal fun attach(content: Content) {
    this.content = content
  }

  /** Where the bar should come to rest, or null if it's already there or still moving. */
  internal fun settleTarget(): Float? {
    val content = content ?: return null
    val offset = state.heightOffset
    val scrollable = content.scrollable()
    return when {
      offset == 0f || scrollable?.isScrollInProgress == true -> null
      scrollable == null || content.scrollOffset() <= 0f -> 0f
      state.collapsedFraction == 1f -> null
      state.collapsedFraction < HALF -> 0f
      else -> state.heightOffsetLimit
    }
  }

  internal data class Content(
    val scrollable: () -> ScrollableState?,
    val scrollOffset: () -> Float,
    val movesWithBar: () -> Boolean,
  )

  private companion object {
    const val HALF = 0.5f
  }
}

/** Null when the window is tall enough to keep the top bar on screen. */
@Composable
internal fun rememberCollapsingTopBarBehavior(): CollapsingTopBarBehavior? {
  if (!isCompactHeight()) return null
  val state = rememberTopAppBarState()
  return remember(state) { CollapsingTopBarBehavior(state) }
}

@Composable
internal fun CollapsingTopBarEffect(
  behavior: CollapsingTopBarBehavior,
  content: CollapsingTopBarBehavior.Content,
) {
  SideEffect { behavior.attach(content) }

  LaunchedEffect(behavior) {
    // Only pick the target once. Resizing the bar can move the content off its top, which would
    // change the target partway and leave the bar going back and forth
    snapshotFlow { behavior.settleTarget() != null }
      .collectLatest { isUnsettled ->
        val target = if (isUnsettled) behavior.settleTarget() else null
        if (target != null) {
          animate(initialValue = behavior.state.heightOffset, targetValue = target) { value, _ ->
            behavior.state.heightOffset = value
          }
        }
      }
  }
}

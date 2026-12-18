package aktual.core.ui

import aktual.budget.model.SyncState
import aktual.core.model.PingState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf

@Immutable
sealed interface BottomBarState {
  value object Hidden : BottomBarState

  /** [syncState] is null when the open budget is local-only, so there's nothing to sync. */
  @Immutable
  value class Visible(
    val pingState: PingState,
    val syncState: SyncState?,
    val budgetName: String?,
  ) : BottomBarState
}

// Lets a layout that already shows the bar's details hide it while composed
@Stable
class BottomStatusBarVisibility {
  private var hiders by mutableIntStateOf(0)

  val isHidden: Boolean
    get() = hiders > 0

  internal fun hide() {
    hiders++
  }

  internal fun unhide() {
    hiders--
  }
}

val LocalBottomStatusBarVisibility = staticCompositionLocalOf { BottomStatusBarVisibility() }

@Composable
fun HideBottomStatusBar() {
  val visibility = LocalBottomStatusBarVisibility.current
  DisposableEffect(visibility) {
    visibility.hide()
    onDispose { visibility.unhide() }
  }
}

// Opens the sync status sheet, or null when the open budget can't sync
val LocalSyncSheetOpener = compositionLocalOf<(() -> Unit)?> { null }

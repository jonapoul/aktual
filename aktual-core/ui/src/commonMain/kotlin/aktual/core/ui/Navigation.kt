package aktual.core.ui

import aktual.core.utils.AppCloser
import androidx.compose.runtime.Composable
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState

/**
 * Handles the back gesture or button on Android, a swipe from the edge of the screen on iOS, and
 * the Escape key on desktop. NavDisplay gets its back events from the same place.
 */
@Composable
fun BackHandler(enabled: Boolean = true, onBack: () -> Unit) =
  NavigationBackHandler(
    state = rememberNavigationEventState(NavigationEventInfo.None),
    isBackEnabled = enabled,
    onBackCompleted = onBack,
  )

@Composable expect fun rememberAppCloser(): AppCloser

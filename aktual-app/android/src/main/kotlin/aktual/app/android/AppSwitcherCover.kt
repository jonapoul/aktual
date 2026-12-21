package aktual.app.android

import android.app.Activity
import android.graphics.Color
import android.os.Build.VERSION.SDK_INT
import android.os.Build.VERSION_CODES.Q
import android.os.Build.VERSION_CODES.TIRAMISU
import android.view.View
import android.view.ViewGroup.LayoutParams
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.WindowManager.LayoutParams.FLAG_SECURE
import android.view.inspector.WindowInspector
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import androidx.core.view.isVisible

/**
 * Shows our own "content hidden" screen in the system's app switcher. Android draws a blank card
 * for a window with FLAG_SECURE, so the flag comes off while the app is paused, but only once the
 * cover is on screen. If the snapshot is taken any earlier, it's the blank card.
 *
 * Android can take the snapshot within a few frames of pausing. So the cover is a view that's
 * composed in advance and kept invisible, and showing it only takes a redraw.
 */
internal class AppSwitcherCover(private val activity: Activity) {
  private var view: View? = null
  private var pendingCommit: Runnable? = null

  /** Call after setting the activity's own content, so that the cover goes on top. */
  fun attach(content: @Composable () -> Unit) {
    val composeView =
      ComposeView(activity).apply {
        visibility = View.INVISIBLE
        // In case the content somehow isn't ready
        setBackgroundColor(Color.BLACK)
        setContent(content)
      }
    activity.addContentView(composeView, LayoutParams(MATCH_PARENT, MATCH_PARENT))
    view = composeView
  }

  fun show() {
    // With recents screenshots disabled, the snapshot never includes the cover
    if (SDK_INT >= TIRAMISU) return
    // Older versions can't tell us when the cover has been drawn. In split screen the app can be
    // paused while still in use
    if (SDK_INT < Q || activity.isInMultiWindowMode || activity.isChangingConfigurations) return
    val cover = view ?: return
    if (cover.isVisible) return
    cover.isVisible = true

    val commit = Runnable { onDrawn() }
    pendingCommit = commit
    // For the next frame drawn, which is the first one with the cover
    activity.window.decorView.viewTreeObserver.registerFrameCommitCallback(commit)
  }

  fun hide(isSecure: Boolean) {
    val cover = view ?: return
    if (SDK_INT < Q || !cover.isVisible) return
    // Before uncovering, so the content is never drawn in an unprotected window
    if (isSecure) activity.window.addFlags(FLAG_SECURE)
    cover.visibility = View.INVISIBLE
    pendingCommit?.let(activity.window.decorView.viewTreeObserver::unregisterFrameCommitCallback)
    pendingCommit = null
  }

  @RequiresApi(Q)
  private fun onDrawn() {
    // Null if the cover was hidden again in the meantime
    if (pendingCommit == null) return
    pendingCommit = null
    // Dialogs and sheets are separate windows, drawn on top of the cover
    val hasOtherWindows = WindowInspector.getGlobalWindowViews().size > 1
    if (!hasOtherWindows) activity.window.clearFlags(FLAG_SECURE)
  }
}

package aktual.app.android

import android.app.Activity
import android.os.Build.VERSION.SDK_INT
import android.os.Build.VERSION_CODES.Q
import android.view.WindowManager.LayoutParams.FLAG_SECURE
import android.view.inspector.WindowInspector
import androidx.annotation.RequiresApi
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Shows our own "content hidden" screen in the system's app switcher. Android draws a blank card
 * for a window with FLAG_SECURE, so the flag comes off while the app is paused, but only once the
 * cover is on screen. If the snapshot is taken any earlier, it's the blank card.
 */
internal class AppSwitcherCover(private val activity: Activity) {
  var isVisible by mutableStateOf(false)
    private set

  private var pendingCommit: Runnable? = null

  fun show() {
    // Older versions can't tell us when the cover has been drawn. In split screen the app can be
    // paused while still in use
    if (SDK_INT < Q || activity.isInMultiWindowMode || activity.isChangingConfigurations) return
    isVisible = true
  }

  fun hide(isSecure: Boolean) {
    if (!isVisible) return
    // Before uncovering, so the content is never drawn in an unprotected window
    if (isSecure) activity.window.addFlags(FLAG_SECURE)
    isVisible = false
    if (SDK_INT >= Q) cancelPendingCommit()
  }

  /** Call when the cover enters the composition, so that the next frame drawn includes it. */
  fun onComposed() {
    if (SDK_INT < Q || !isVisible) return
    cancelPendingCommit()
    val decorView = activity.window.decorView
    val commit =
      object : Runnable {
        override fun run() {
          decorView.post { if (pendingCommit === this) onDrawn() }
        }
      }
    pendingCommit = commit
    decorView.viewTreeObserver.registerFrameCommitCallback(commit)
  }

  @RequiresApi(Q)
  private fun onDrawn() {
    pendingCommit = null
    // Dialogs and sheets are separate windows, drawn on top of the cover
    val hasOtherWindows = WindowInspector.getGlobalWindowViews().size > 1
    if (isVisible && !hasOtherWindows) activity.window.clearFlags(FLAG_SECURE)
  }

  @RequiresApi(Q)
  private fun cancelPendingCommit() {
    pendingCommit?.let(activity.window.decorView.viewTreeObserver::unregisterFrameCommitCallback)
    pendingCommit = null
  }
}

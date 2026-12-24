package aktual.app.ios

import kotlinx.cinterop.ExperimentalForeignApi
import platform.UIKit.UIColor
import platform.UIKit.UIView
import platform.UIKit.UIViewAutoresizingFlexibleHeight
import platform.UIKit.UIViewAutoresizingFlexibleWidth
import platform.UIKit.UIWindow
import platform.UIKit.systemBackgroundColor

/**
 * Blanks out the whole window, including any dialogs, sheets and file pickers on top of the app.
 */
internal class PrivacyCover {
  private val view =
    UIView().apply {
      backgroundColor = UIColor.systemBackgroundColor
      autoresizingMask = UIViewAutoresizingFlexibleWidth or UIViewAutoresizingFlexibleHeight
    }

  @OptIn(ExperimentalForeignApi::class)
  fun show(window: UIWindow) {
    view.setFrame(window.bounds)
    // Moves it to the front if it's already there
    window.addSubview(view)
  }

  fun hide() = view.removeFromSuperview()
}

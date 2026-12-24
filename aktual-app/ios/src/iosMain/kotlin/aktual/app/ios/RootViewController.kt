package aktual.app.ios

import aktual.core.ui.StatusBar
import kotlinx.cinterop.ExperimentalForeignApi
import platform.UIKit.UIStatusBarStyle
import platform.UIKit.UIStatusBarStyleDarkContent
import platform.UIKit.UIStatusBarStyleDefault
import platform.UIKit.UIStatusBarStyleLightContent
import platform.UIKit.UIViewAutoresizingFlexibleHeight
import platform.UIKit.UIViewAutoresizingFlexibleWidth
import platform.UIKit.UIViewController
import platform.UIKit.addChildViewController
import platform.UIKit.didMoveToParentViewController

/** Holds the Compose UI. iOS asks the window's root view controller for the status bar style. */
internal class RootViewController(private val createContent: (StatusBar) -> UIViewController) :
  UIViewController(nibName = null, bundle = null) {
  private var statusBarStyle: UIStatusBarStyle = UIStatusBarStyleDefault

  @OptIn(ExperimentalForeignApi::class)
  override fun viewDidLoad() {
    super.viewDidLoad()
    val content = createContent(StatusBar(::setDarkText))
    addChildViewController(content)
    content.view.setFrame(view.bounds)
    content.view.autoresizingMask =
      UIViewAutoresizingFlexibleWidth or UIViewAutoresizingFlexibleHeight
    view.addSubview(content.view)
    content.didMoveToParentViewController(this)
  }

  override fun preferredStatusBarStyle(): UIStatusBarStyle = statusBarStyle

  private fun setDarkText(isDark: Boolean) {
    statusBarStyle = if (isDark) UIStatusBarStyleDarkContent else UIStatusBarStyleLightContent
    setNeedsStatusBarAppearanceUpdate()
  }
}

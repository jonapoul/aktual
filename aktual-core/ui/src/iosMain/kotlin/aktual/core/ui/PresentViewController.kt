package aktual.core.ui

import platform.UIKit.UIViewController

/** Shows [controller] over anything already being shown. UIKit ignores it otherwise. */
internal fun UIViewController.presentOnTop(controller: UIViewController) {
  var top = this
  while (true) {
    top = top.presentedViewController?.takeUnless { it.isBeingDismissed() } ?: break
  }
  top.presentViewController(controller, animated = true, completion = null)
}

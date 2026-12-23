package aktual.budget.formula

import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSCaseInsensitiveSearch
import platform.Foundation.NSDiacriticInsensitiveSearch
import platform.Foundation.NSLocale
import platform.Foundation.NSMakeRange
import platform.Foundation.NSString
import platform.Foundation.compare

@OptIn(ExperimentalForeignApi::class)
internal actual fun compareText(left: String, right: String): Int =
  @Suppress("CAST_NEVER_SUCCEEDS")
  (left as NSString)
    .compare(
      string = right,
      options = NSCaseInsensitiveSearch or NSDiacriticInsensitiveSearch,
      range = NSMakeRange(0u, left.length.toULong()),
      locale = US,
    )
    .toInt()

private val US = NSLocale(localeIdentifier = "en_US")

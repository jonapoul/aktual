package aktual.budget.formula

import platform.Foundation.NSString
import platform.Foundation.decomposedStringWithCanonicalMapping

internal actual fun stripAccents(text: String): String =
  @Suppress("CAST_NEVER_SUCCEEDS")
  (text as NSString).decomposedStringWithCanonicalMapping.replace(COMBINING_ACCENTS, "")

private val COMBINING_ACCENTS = Regex("[\\u0300-\\u036f]")

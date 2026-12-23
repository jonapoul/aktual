package aktual.budget.rules.domain

import platform.Foundation.NSString
import platform.Foundation.decomposedStringWithCanonicalMapping

internal actual fun stripDiacritics(value: String): String =
  @Suppress("CAST_NEVER_SUCCEEDS")
  (value as NSString).decomposedStringWithCanonicalMapping.replace(COMBINING_MARKS, "")

private val COMBINING_MARKS = Regex("\\p{M}")

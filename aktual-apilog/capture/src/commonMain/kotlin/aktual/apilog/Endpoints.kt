package aktual.apilog

// Swaps ID-like path segments for "{id}", so calls to the same endpoint group together
internal fun normaliseEndpoint(path: String): String =
  path
    .split('/')
    .joinToString("/") { segment -> if (segment.looksLikeId()) "{id}" else segment }
    .ifEmpty { "/" }

private val Uuid =
  Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")
private val Digits = Regex("\\d+")
private val LongHex = Regex("[0-9a-fA-F]{16,}")

private fun String.looksLikeId(): Boolean = matches(Digits) || matches(Uuid) || matches(LongHex)

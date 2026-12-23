package aktual.budget.rules.domain

// Ported from upstream's packages/loot-core/src/shared/unicodeLike.ts (actualbudget/actual#9926),
// where the text of a "contains" condition is escaped, so its wildcards are matched literally
fun containsNormalised(value: String, text: String): Boolean = normalise(text) in normalise(value)

// getNormalisedString in packages/loot-core/src/shared/normalisation.ts
fun normalise(value: String): String {
  var lower = value.lowercase()
  for ([from, to] in LETTER_REPLACEMENTS) lower = lower.replace(from, to)
  return stripDiacritics(lower)
}

private val LETTER_REPLACEMENTS = listOf("ł" to "l", "ø" to "o", "ß" to "ss", "œ" to "oe")

/** Decomposes [value] and drops the combining marks, so "é" becomes "e" */
internal expect fun stripDiacritics(value: String): String

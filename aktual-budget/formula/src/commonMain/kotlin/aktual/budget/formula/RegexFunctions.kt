package aktual.budget.formula

// Ported from upstream's packages/loot-core/src/shared/formulas/customFunctions.ts
// (actualbudget/actual#9236). Flags follow JavaScript's RegExp, but patterns use Kotlin's syntax
internal val REGEX_FUNCTIONS: Map<String, FormulaFunction> =
  mapOf(
    "REGEXEXTRACT" to
      formulaFunction(Param(Text), Param(Text), Param(Text, default = TextValue(""))) { args ->
        val regex = JsRegex.of(args.text(1), args.text(2)) ?: return@formulaFunction INVALID_REGEX
        val matches = regex.matches(args.text(0))
        val first = matches.firstOrNull()?.extracted()
        when {
          first == null -> TextValue("")
          regex.global -> ArrayValue(matches.map { it.extracted() })
          else -> first.singleOrNull() ?: ArrayValue(listOf(first))
        }
      },
    "REGEXMATCH" to
      formulaFunction(Param(Text), Param(Text), Param(Text, default = TextValue(""))) { args ->
        val regex = JsRegex.of(args.text(1), args.text(2)) ?: return@formulaFunction INVALID_REGEX
        BooleanValue(regex.first(args.text(0)) != null)
      },
    "REGEXREPLACE" to
      formulaFunction(
        Param(Text),
        Param(Text),
        Param(Text, default = TextValue("")),
        Param(Text, default = TextValue("g")),
      ) { args ->
        val regex = JsRegex.of(args.text(1), args.text(3)) ?: return@formulaFunction INVALID_REGEX
        TextValue(regex.replace(args.text(0), args.text(2)))
      },
  )

private val INVALID_REGEX = ErrorValue(Value, InvalidRegex)

// The match itself when there are no capture groups, otherwise every group's text
private fun MatchResult.extracted(): List<FormulaValue> =
  if (groupValues.size == 1) listOf(TextValue(value)) else groupValues.drop(1).map(::TextValue)

private class JsRegex(
  private val regex: Regex,
  val global: Boolean,
  // Only matches where the last match ended, starting at the beginning
  private val sticky: Boolean,
) {
  fun first(text: String): MatchResult? = if (sticky) regex.matchAt(text, 0) else regex.find(text)

  // Every match with the global flag, otherwise just the first
  fun matches(text: String): List<MatchResult> =
    when {
      !global -> listOfNotNull(first(text))
      sticky -> generateSequence(first(text)) { previous -> next(text, previous) }.toList()
      else -> regex.findAll(text).toList()
    }

  // String.replace, where the replacement can use "$1" and the other JavaScript patterns
  fun replace(text: String, replacement: String): String = buildString {
    var position = 0
    for (match in matches(text)) {
      val index = match.range.first
      append(text, position, index)
      append(substitution(text, index, match.value, replacement, match.groupValues.drop(1)))
      position = index + match.value.length
    }
    append(text, position, text.length)
  }

  // An empty match would match again in the same place, so JavaScript moves on one character
  private fun next(text: String, previous: MatchResult): MatchResult? {
    val end = previous.range.first + previous.value.length
    val index = if (previous.value.isEmpty()) end + 1 else end
    return if (index > text.length) null else regex.matchAt(text, index)
  }

  companion object {
    private const val FLAGS = "dgimsuvy"

    // Null where JavaScript would throw: an unknown or repeated flag, or a bad pattern
    fun of(pattern: String, flags: String): JsRegex? {
      val valid =
        flags.all { it in FLAGS } &&
          flags.toSet().size == flags.length &&
          !('u' in flags && 'v' in flags)
      if (!valid) return null
      val inline = buildString {
        // JavaScript ignores case across all of Unicode, not just ASCII
        if ('i' in flags) append("iu")
        if ('m' in flags) append('m')
        if ('s' in flags) append('s')
      }
      val prefix = if (inline.isEmpty()) "" else "(?$inline)"
      val regex =
        try {
          Regex(prefix + pattern)
        } catch (_: IllegalArgumentException) {
          return null
        }
      return JsRegex(regex, global = 'g' in flags, sticky = 'y' in flags)
    }
  }
}

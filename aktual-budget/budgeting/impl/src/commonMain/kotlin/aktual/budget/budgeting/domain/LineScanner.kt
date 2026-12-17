package aktual.budget.budgeting.domain

/**
 * Reads a line left to right the way upstream's PEG grammar does: each read takes as much as it
 * can, and is never retried with less. A read that doesn't match throws, which [optional] and
 * [firstOf] catch to go back to where they started.
 */
internal class LineScanner(private val text: String) {
  private var position = 0

  val isAtEnd: Boolean
    get() = position == text.length

  fun <T : Any> optional(read: () -> T): T? {
    val start = position
    return try {
      read()
    } catch (_: Mismatch) {
      position = start
      null
    }
  }

  fun <T : Any> firstOf(vararg reads: () -> T): T =
    reads.firstNotNullOfOrNull(::optional) ?: mismatch()

  fun spaces() {
    readWhile { it in SPACES }
  }

  fun literal(value: String, ignoreCase: Boolean = true) {
    if (!text.startsWith(value, position, ignoreCase)) mismatch()
    position += value.length
  }

  // A literal with any spaces before it, or none
  fun word(value: String) {
    spaces()
    literal(value)
  }

  fun skipIf(predicate: (Char) -> Boolean): Boolean {
    val matches = text.getOrNull(position)?.let(predicate) == true
    if (matches) position++
    return matches
  }

  fun digits(count: Int? = null): String {
    val digits = readWhile(max = count ?: text.length) { it in DIGITS }
    if (digits.isEmpty() || count != null && digits.length != count) mismatch()
    return digits
  }

  // The point can have nothing after it, like "10."
  fun decimal(maxDecimals: Int = MAX_VALUE): Double {
    val whole = digits()
    val fraction = if (skipIf { it == '.' }) readWhile(maxDecimals) { it in DIGITS } else ""
    return "$whole.${fraction}0".toDouble()
  }

  // Can't have leading zeroes
  fun positiveInt(): Int {
    if (text.getOrNull(position) == '0') mismatch()
    return digits().toIntOrNull() ?: mismatch()
  }

  // Everything up to where [end] would match, or an unreadable character
  fun textUntil(unreadable: String, end: () -> Unit = { mismatch() }): String {
    val start = position
    while (!isAtEnd && text[position] !in unreadable && !isAt(end)) position++
    if (position == start) mismatch()
    return text.substring(start, position)
  }

  fun mismatch(): Nothing = throw Mismatch("Unexpected text at $position")

  private fun isAt(read: () -> Unit): Boolean {
    val start = position
    return (optional(read) != null).also { position = start }
  }

  private inline fun readWhile(max: Int = text.length, predicate: (Char) -> Boolean): String {
    val start = position
    while (!isAtEnd && position - start < max && predicate(text[position])) position++
    return text.substring(start, position)
  }

  class Mismatch(message: String) : Exception(message)

  private companion object {
    const val SPACES = " \t"
    val DIGITS = '0'..'9'
  }
}

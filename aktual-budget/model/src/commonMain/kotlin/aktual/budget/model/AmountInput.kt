package aktual.budget.model

import kotlin.math.abs
import kotlin.math.round

/**
 * Reads a typed, unsigned amount like "1,200.50" or "1.200,50". The last separator counts as the
 * decimal point when one or two digits follow it, otherwise separators are ignored. Blank input is
 * zero. With [format], text that could mean two amounts is null instead, see [isUnambiguous].
 */
fun parseAmountInput(text: String, format: NumberFormat? = null): Amount? {
  if (text.isBlank()) return Zero
  val cleaned = text.filter { it.isDigit() || isSeparator(it) }
  if (cleaned.none { it.isDigit() }) return null
  if (format != null && !isUnambiguous(cleaned, format)) return null

  val separator = cleaned.indexOfLast(::isSeparator)
  val decimals = cleaned.length - separator - 1
  val hasFraction = separator >= 0 && decimals in 0..MAX_DECIMALS
  val whole = if (hasFraction) cleaned.substring(0, separator) else cleaned
  val fraction = if (hasFraction) cleaned.substring(separator + 1) else ""

  val digits = whole.filter { it.isDigit() }.ifEmpty { "0" } + fraction.padEnd(MAX_DECIMALS, '0')
  return digits.toLongOrNull()?.let { Amount(it) }
}

/** The unsigned amount as plain text to edit, like "1200.50", or blank for zero */
fun Amount.toInputText(): String {
  val cents = abs(toLong())
  if (cents == 0L) return ""
  return "${cents / CENTS}.${(cents % CENTS).toString().padStart(MAX_DECIMALS, '0')}"
}

// "12.345" could be a typo for 12.34 or mean 12,345, and "1.2.5" means nothing. So past a decimal
// point of up to two decimals, and with no point at all, the only separator allowed is the
// format's thousands separator, between groups of three digits
private fun isUnambiguous(cleaned: String, format: NumberFormat): Boolean {
  val last = cleaned.indexOfLast(::isSeparator)
  if (last < 0) return true
  val hasPoint = cleaned.length - last - 1 <= MAX_DECIMALS
  val whole = if (hasPoint) cleaned.substring(0, last) else cleaned
  return whole.none(::isSeparator) || isGrouped(whole, format)
}

// Indian grouping puts two digits in each group but the last, as in 1,20,000
private fun isGrouped(whole: String, format: NumberFormat): Boolean {
  val separator = format.thousandsSeparator.singleOrNull()?.takeIf(::isSeparator) ?: return false
  val middleSize = if (format == CommaDotIn) INDIAN_GROUP_SIZE else GROUP_SIZE
  val groups = whole.split(separator)
  return groups.all { group -> group.isNotEmpty() && group.all { it.isDigit() } } &&
    groups.first().length <= maxOf(GROUP_SIZE, middleSize) &&
    groups.last().length == GROUP_SIZE &&
    groups.drop(1).dropLast(1).all { it.length == middleSize }
}

private const val MAX_DECIMALS = 2
private const val GROUP_SIZE = 3
private const val INDIAN_GROUP_SIZE = 2
private const val CENTS = 100
private const val CENTS_PER_UNIT = 100.0

/**
 * Reads typed arithmetic like "120 + 35.50" or "-1,200 ÷ 3", as upstream's amount inputs do with
 * evalArithmetic. Operands are read by [parseAmountInput], with [format] if given, × and ÷ bind
 * tighter than + and −, and the result is rounded to the cent. Blank input is zero.
 */
fun evaluateAmountInput(text: String, format: NumberFormat? = null): Amount? {
  if (text.isBlank()) return Zero
  val tokens = tokenise(text, format) ?: return null
  return ArithmeticParser(tokens).parse()?.let { Amount(round(it * CENTS_PER_UNIT).toLong()) }
}

/**
 * Like [evaluateAmountInput], for text typed on a keypad, which has no thousands separator. A
 * number there with a second point or a third decimal is a typo, so it's null rather than read as
 * thousands. An operator at the end hasn't been given its number yet, so it's left out.
 */
fun evaluateKeypadInput(text: String): Amount? {
  val complete = text.trimTrailingOperators()
  val isWellFormed = complete.split(OPERATOR_PATTERN).all(::isKeypadNumber)
  return if (isWellFormed) evaluateAmountInput(complete) else null
}

/** The text without the operators, and any spaces, at its end */
fun String.trimTrailingOperators(): String = trimEnd { it in OPERATORS || it.isWhitespace() }

private fun isKeypadNumber(text: String): Boolean {
  val point = text.indexOfFirst(::isSeparator)
  if (point < 0) return true
  val decimals = text.substring(point + 1)
  return decimals.none(::isSeparator) && decimals.count { it.isDigit() } <= MAX_DECIMALS
}

/**
 * Reads text pasted over an amount, like "1,200.50", "-12" or "$45.00". It's read as arithmetic
 * where it can be, and otherwise by [parseAmountInput], which skips anything but digits and
 * separators. Blank text is null, so pasting nothing leaves the amount alone.
 */
fun parsePastedAmount(text: String): Amount? {
  if (text.isBlank()) return null
  return evaluateAmountInput(text) ?: parseAmountInput(text)
}

/** Like [toInputText], with a leading minus when negative */
fun Amount.toSignedInputText(): String = if (this < Zero) "-${toInputText()}" else toInputText()

private sealed interface Token {
  value class Number(val value: Double) : Token

  value class Operator(val symbol: Char) : Token
}

private fun tokenise(text: String, format: NumberFormat?): List<Token>? {
  val tokens = mutableListOf<Token>()
  val number = StringBuilder()
  fun flush(): Boolean {
    if (number.isEmpty()) return true
    val amount = parseAmountInput(number.toString(), format) ?: return false
    tokens += Token.Number(amount.toLong().toDouble() / CENTS_PER_UNIT)
    number.clear()
    return true
  }

  for (char in text) {
    val operator = OPERATORS[char]
    when {
      char.isDigit() || isSeparator(char) -> number.append(char)
      operator != null -> if (flush()) tokens += Token.Operator(operator) else return null
      char.isWhitespace() -> continue
      else -> return null
    }
  }
  return if (flush()) tokens else null
}

private class ArithmeticParser(private val tokens: List<Token>) {
  private var position = 0

  fun parse(): Double? {
    val result = sum() ?: return null
    return result.takeIf { position == tokens.size && it.isFinite() }
  }

  private fun sum(): Double? {
    var result = product() ?: return null
    while (true) {
      val operator = (tokens.getOrNull(position) as? Token.Operator)?.symbol
      if (operator != '+' && operator != '-') return result
      position++
      val next = product() ?: return null
      result = if (operator == '+') result + next else result - next
    }
  }

  private fun product(): Double? {
    var result = unary() ?: return null
    while (true) {
      val operator = (tokens.getOrNull(position) as? Token.Operator)?.symbol
      if (operator != '*' && operator != '/') return result
      position++
      val next = unary() ?: return null
      result = if (operator == '*') result * next else result / next
    }
  }

  private fun unary(): Double? =
    when (val token = tokens.getOrNull(position++)) {
      is Token.Number -> token.value
      is Token.Operator if token.symbol == '-' -> unary()?.let { -it }
      is Token.Operator if token.symbol == '+' -> unary()
      is Token.Operator,
      null -> null
    }
}

// Typed and keypad symbols, mapped to what the parser reads
private val OPERATORS =
  mapOf(
    '+' to '+',
    '-' to '-',
    '−' to '-',
    '*' to '*',
    '×' to '*',
    '/' to '/',
    '÷' to '/',
  )

private val OPERATOR_PATTERN =
  Regex(OPERATORS.keys.joinToString("|") { Regex.escape(it.toString()) })

private fun isSeparator(char: Char) = char == '.' || char == ','

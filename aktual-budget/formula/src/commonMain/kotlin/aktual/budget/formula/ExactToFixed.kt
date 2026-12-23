package aktual.budget.formula

import aktual.core.model.jsNumberToString

/**
 * JavaScript's `toFixed`, which rounds the exact binary value half up. iOS has no BigDecimal, so
 * this works out the digits by hand.
 */
internal fun exactToFixed(value: Double, digits: Int): String =
  when {
    // Keeps the sign when rounding to zero, e.g. "-0.00"
    value < 0 -> "-" + exactToFixed(-value, digits)
    value.isNaN() || value >= MAX_FIXED -> jsNumberToString(value)
    else -> roundedDigits(value, digits)
  }

private fun roundedDigits(value: Double, digits: Int): String {
  val bits = value.toRawBits()
  val exponentBits = (bits ushr MANTISSA_BITS).toInt() and EXPONENT_MASK
  val fraction = bits and (1L shl MANTISSA_BITS) - 1
  // value = mantissa * 2^exponent. The smallest numbers have no implicit leading bit
  val mantissa = if (exponentBits == 0) fraction else fraction or (1L shl MANTISSA_BITS)
  val exponent = maxOf(exponentBits, 1) - EXPONENT_BIAS

  // Dividing by 2^n is the same as multiplying by 5^n, then moving the decimal point n places
  val places = maxOf(-exponent, 0)
  val number = DecimalDigits(mantissa)
  repeat(maxOf(exponent, 0)) { number *= 2 }
  repeat(places) { number *= HALF_AS_TENTHS }

  val all = number.toString().padStart(places + 1, '0')
  val point = all.length - places
  val exact = all.padEnd(point + digits + 1, '0')
  val kept = exact.take(point + digits)
  val rounded = if (exact[point + digits] >= '5') kept.increment() else kept
  if (digits == 0) return rounded
  return rounded.dropLast(digits) + "." + rounded.takeLast(digits)
}

private fun String.increment(): String {
  val nines = takeLastWhile { it == '9' }.length
  val zeros = "0".repeat(nines)
  if (nines == length) return "1$zeros"
  val index = length - nines - 1
  return take(index) + (this[index] + 1) + zeros
}

// A whole number of any size, stored nine digits at a time with the smallest first
private class DecimalDigits(value: Long) {
  private val groups = mutableListOf(value % GROUP, value / GROUP % GROUP, value / GROUP / GROUP)

  operator fun timesAssign(factor: Int) {
    var carry = 0L
    for (i in groups.indices) {
      val product = groups[i] * factor + carry
      groups[i] = product % GROUP
      carry = product / GROUP
    }
    if (carry > 0) groups += carry
  }

  override fun toString(): String =
    groups
      .asReversed()
      .joinToString(separator = "") { it.toString().padStart(GROUP_DIGITS, '0') }
      .trimStart('0')

  private companion object {
    const val GROUP = 1_000_000_000L
    const val GROUP_DIGITS = 9
  }
}

private const val MANTISSA_BITS = 52
private const val HALF_AS_TENTHS = 5
private const val EXPONENT_MASK = 0x7FF
private const val EXPONENT_BIAS = 1075
private const val MAX_FIXED = 1e21

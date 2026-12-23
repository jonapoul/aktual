package aktual.core.model

import kotlin.math.abs

/** As JavaScript's `Number.prototype.toString`, like "52", "0.00001" or "1.5e-7" */
fun jsNumberToString(value: Double): String {
  if (value.isNaN()) return "NaN"
  if (value.isInfinite()) return if (value > 0) "Infinity" else "-Infinity"
  if (value == 0.0) return "0"
  if (value < 0) return "-" + jsNumberToString(-value)

  val javaString = value.toString()
  val mantissa = javaString.substringBefore('E')
  val exponent = javaString.substringAfter('E', missingDelimiterValue = "0").toInt()
  val integerPart = mantissa.substringBefore('.')
  val allDigits = integerPart + mantissa.substringAfter('.', missingDelimiterValue = "")
  val leadingZeros = allDigits.length - allDigits.trimStart('0').length
  val digits = allDigits.trimStart('0').trimEnd('0')
  val k = digits.length
  val n = integerPart.length + exponent - leadingZeros

  return when {
    n in k..MAX_PLAIN_EXPONENT -> digits + "0".repeat(n - k)
    n in 1..MAX_PLAIN_EXPONENT -> digits.substring(0, n) + "." + digits.substring(n)
    n in MIN_PLAIN_EXPONENT..0 -> "0." + "0".repeat(-n) + digits
    else -> exponential(digits, exponent = n - 1)
  }
}

private fun exponential(digits: String, exponent: Int): String {
  val sign = if (exponent >= 0) "+" else "-"
  val significand = if (digits.length == 1) digits else digits.first() + "." + digits.substring(1)
  return "${significand}e$sign${abs(exponent)}"
}

private const val MAX_PLAIN_EXPONENT = 21
private const val MIN_PLAIN_EXPONENT = -5

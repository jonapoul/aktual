package aktual.budget.model

import aktual.core.model.toFixed
import androidx.compose.runtime.Immutable
import kotlin.jvm.JvmInline
import kotlin.math.absoluteValue
import kotlin.math.roundToLong

/** Stores an amount of money, e.g. £123.45 is stored in [value] as the integer 12345. */
@JvmInline
@Immutable
value class Amount(private val value: Long) : Comparable<Amount> {
  constructor(value: Int) : this(value.toLong())

  constructor(value: Short) : this(value.toLong())

  constructor(value: Float) : this((value * FACTOR).roundToLong())

  constructor(value: Double) : this((value * FACTOR).roundToLong())

  override fun toString(): String = toDouble().toFixed(STORED_DECIMALS)

  override fun compareTo(other: Amount): Int = value.compareTo(other.value)

  operator fun plus(other: Amount) = Amount(value + other.value)

  operator fun minus(other: Amount) = this + -other

  operator fun unaryMinus() = Amount(-value)

  operator fun div(other: Amount): Float = (value.toDouble() / other.value.toDouble()).toFloat()

  fun toFloat(): Float = toDouble().toFloat()

  fun toDouble(): Double = value / FACTOR

  fun toLong(): Long = value

  fun isPositive() = this >= Zero

  fun toString(
    numberFormatConfig: NumberFormatConfig,
    currencyConfig: CurrencyConfig,
    includeSign: Boolean,
    isPrivacyEnabled: Boolean,
    includeSymbol: Boolean = true,
  ): String = buildString {
    val [currency, position, addSpace] = currencyConfig
    val hasSymbol = includeSymbol && currency != None
    if (position == BeforeAmount && hasSymbol) {
      append(currency.symbol)
      if (addSpace) append(" ")
    }

    if (isPrivacyEnabled) {
      append(PRIVACY_MASK)
    } else {
      appendNumber(numberFormatConfig, currency, includeSign)
    }

    if (position == AfterAmount && hasSymbol) {
      if (addSpace) append(" ")
      append(currency.symbol)
    }
  }

  private fun StringBuilder.appendNumber(
    numberFormatConfig: NumberFormatConfig,
    currency: Currency,
    includeSign: Boolean,
  ) {
    if (includeSign && value > 0) append("+")
    if (value < 0) append("-")

    val [format, hideFraction] = numberFormatConfig

    val decimalPlaces = if (hideFraction) 0 else currency.decimalPlaces
    append(magnitude(format, decimalPlaces))
  }

  private fun magnitude(format: NumberFormat, decimalPlaces: Int): String {
    val cents = value.absoluteValue
    val whole = if (decimalPlaces == 0) roundHalfEven(cents) else cents / CENTS
    val grouped = groupThousands(whole.toString(), format)
    if (decimalPlaces == 0) return grouped
    val fraction = (cents % CENTS).toString().padStart(STORED_DECIMALS, '0')
    return grouped + format.decimalSeparator + fraction.padEnd(decimalPlaces, '0')
  }

  companion object {
    private const val FACTOR = 100.0

    // Fixed length, so the mask doesn't give away the size of the amount
    const val PRIVACY_MASK = "•••••"
    val Zero = Amount(0L)

    private const val CENTS = 100L
    private const val STORED_DECIMALS = 2
    private const val GROUP_SIZE = 3
    private const val INDIAN_GROUP_SIZE = 2

    private fun roundHalfEven(cents: Long): Long {
      val whole = cents / CENTS
      val twiceRemainder = cents % CENTS * 2
      val roundsUp = twiceRemainder > CENTS || twiceRemainder == CENTS && whole % 2 == 1L
      return if (roundsUp) whole + 1 else whole
    }

    // The last group has three digits. India puts two in each of the others, as in 1,20,000
    private fun groupThousands(digits: String, format: NumberFormat): String {
      if (digits.length <= GROUP_SIZE) return digits
      val size = if (format == CommaDotIn) INDIAN_GROUP_SIZE else GROUP_SIZE
      val groups = digits.dropLast(GROUP_SIZE).reversed().chunked(size) { it.reversed().toString() }
      return (groups.reversed() + digits.takeLast(GROUP_SIZE)).joinToString(
        format.thousandsSeparator,
      )
    }
  }
}

fun Iterable<Amount>.sum(): Amount {
  var total = 0L
  for (amount in this) total += amount.toLong()
  return Amount(total)
}

inline fun <T> Iterable<T>.sumOf(selector: (T) -> Amount): Amount {
  var total = 0L
  for (item in this) total += selector(item).toLong()
  return Amount(total)
}

inline fun <T> Array<T>.sumOf(selector: (T) -> Amount): Amount {
  var total = 0L
  for (item in this) total += selector(item).toLong()
  return Amount(total)
}

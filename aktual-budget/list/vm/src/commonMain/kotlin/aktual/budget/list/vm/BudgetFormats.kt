package aktual.budget.list.vm

import aktual.budget.model.DateFormat
import aktual.budget.model.FirstDayOfWeek
import aktual.budget.model.NumberFormat
import java.text.DecimalFormatSymbols
import java.time.chrono.IsoChronology
import java.time.format.DateTimeFormatterBuilder
import java.time.temporal.WeekFields
import java.util.Locale

// Ported from upstream's packages/desktop-client/src/util/budgetFormats.ts
// (actualbudget/actual#9976)

internal data class BudgetFormats(
  val dateFormat: DateFormat = Default,
  val numberFormat: NumberFormat = Default,
  val firstDayOfWeek: FirstDayOfWeek = Default,
)

/** The supported formats closest to how [locale] writes them. */
internal fun detectBudgetFormats(locale: Locale): BudgetFormats =
  // Nothing can be told from a locale without a language
  if (locale.language.isEmpty()) {
    BudgetFormats()
  } else {
    BudgetFormats(
      dateFormat = detectDateFormat(locale),
      numberFormat = detectNumberFormat(locale),
      firstDayOfWeek = detectFirstDayOfWeek(locale),
    )
  }

// The same fields and separator if that's supported, otherwise the first with the fields in the
// same order
private fun detectDateFormat(locale: Locale): DateFormat {
  val pattern =
    DateTimeFormatterBuilder.getLocalizedDateTimePattern(
      SHORT,
      null,
      IsoChronology.INSTANCE,
      locale,
    )
  val fields =
    DATE_FIELD.findAll(pattern).map { match -> DATE_FIELDS.getValue(match.value.first()) }.toList()
  val separator = pattern.dropWhile(Char::isLetter).takeWhile { !it.isLetter() }.trim()
  return DateFormat.entries.firstOrNull { it.value == fields.joinToString(separator) }
    ?: DateFormat.entries.firstOrNull { it.value.split(NON_LETTERS) == fields }
    ?: Default
}

private fun detectNumberFormat(locale: Locale): NumberFormat {
  val symbols = DecimalFormatSymbols.getInstance(locale)
  val group = symbols.groupingSeparator
  val decimal = symbols.decimalSeparator
  return when {
    // java.text doesn't say that India groups in twos after the first thousand
    group == ',' && decimal == '.' -> if (locale.country == INDIA) CommaDotIn else CommaDot
    group == '.' && decimal == ',' -> DotComma
    group.isWhitespace() && decimal == ',' -> SpaceComma
    // Whatever marks the decimals: Swiss French writes plain numbers with a comma, but money with a
    // dot
    group in APOSTROPHES -> ApostropheDot
    else -> Default
  }
}

// Monday is 1 and Sunday 7
@Suppress("MagicNumber")
private fun detectFirstDayOfWeek(locale: Locale): FirstDayOfWeek {
  val day = WeekFields.of(locale).firstDayOfWeek.value % 7
  return FirstDayOfWeek.entries.first { it.value == day }
}

private val DATE_FIELD = Regex("[dMyu]+")
private val DATE_FIELDS = mapOf('d' to "dd", 'M' to "MM", 'y' to "yyyy", 'u' to "yyyy")
private val NON_LETTERS = Regex("[^A-Za-z]+")
private const val INDIA = "IN"

// Locale data groups Swiss thousands with either, depending on its version
private const val APOSTROPHES = "'\u2019"

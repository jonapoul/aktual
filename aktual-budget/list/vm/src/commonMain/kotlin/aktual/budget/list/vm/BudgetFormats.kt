package aktual.budget.list.vm

import aktual.budget.model.DateFormat
import aktual.budget.model.FirstDayOfWeek
import aktual.budget.model.NumberFormat

// Ported from upstream's packages/desktop-client/src/util/budgetFormats.ts
// (actualbudget/actual#9976)

internal data class BudgetFormats(
  val dateFormat: DateFormat = Default,
  val numberFormat: NumberFormat = Default,
  val firstDayOfWeek: FirstDayOfWeek = Default,
)

/** The supported formats closest to how the locale of [languageTag] writes them. */
internal fun detectBudgetFormats(languageTag: String): BudgetFormats {
  val conventions = localeConventions(languageTag) ?: return BudgetFormats()
  return BudgetFormats(
    dateFormat = detectDateFormat(conventions.datePattern),
    numberFormat = detectNumberFormat(conventions),
    firstDayOfWeek = detectFirstDayOfWeek(conventions),
  )
}

// The same fields and separator if that's supported, otherwise the first with the fields in the
// same order
private fun detectDateFormat(pattern: String): DateFormat {
  val fields =
    DATE_FIELD.findAll(pattern).map { match -> DATE_FIELDS.getValue(match.value.first()) }.toList()
  val separator = pattern.dropWhile(Char::isLetter).takeWhile { !it.isLetter() }.trim()
  return DateFormat.entries.firstOrNull { it.value == fields.joinToString(separator) }
    ?: DateFormat.entries.firstOrNull { it.value.split(NON_LETTERS) == fields }
    ?: Default
}

private fun detectNumberFormat(conventions: LocaleConventions): NumberFormat {
  val group = conventions.groupingSeparator
  val decimal = conventions.decimalSeparator
  return when {
    // The separators don't show that India groups in twos after the first thousand
    group == ',' && decimal == '.' -> if (conventions.country == INDIA) CommaDotIn else CommaDot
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
private fun detectFirstDayOfWeek(conventions: LocaleConventions): FirstDayOfWeek {
  val day = conventions.firstDayOfWeek % 7
  return FirstDayOfWeek.entries.first { it.value == day }
}

private val DATE_FIELD = Regex("[dMyu]+")
private val DATE_FIELDS = mapOf('d' to "dd", 'M' to "MM", 'y' to "yyyy", 'u' to "yyyy")
private val NON_LETTERS = Regex("[^A-Za-z]+")
private const val INDIA = "IN"

// Locale data groups Swiss thousands with either, depending on its version
private const val APOSTROPHES = "'\u2019"

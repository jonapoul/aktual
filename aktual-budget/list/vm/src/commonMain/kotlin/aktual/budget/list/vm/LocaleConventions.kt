package aktual.budget.list.vm

/**
 * How a locale writes dates and numbers.
 *
 * @property datePattern the short date format, like "dd/MM/y"
 * @property country ISO code, or empty if the locale has none
 * @property firstDayOfWeek 1 for Monday to 7 for Sunday
 */
internal data class LocaleConventions(
  val datePattern: String,
  val groupingSeparator: Char,
  val decimalSeparator: Char,
  val country: String,
  val firstDayOfWeek: Int,
)

/** Null if [languageTag] has no language, since nothing can be told from it. */
internal expect fun localeConventions(languageTag: String): LocaleConventions?

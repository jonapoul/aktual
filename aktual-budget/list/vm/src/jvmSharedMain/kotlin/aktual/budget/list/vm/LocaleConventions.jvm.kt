package aktual.budget.list.vm

import java.text.DecimalFormatSymbols
import java.time.chrono.IsoChronology
import java.time.format.DateTimeFormatterBuilder
import java.time.temporal.WeekFields
import java.util.Locale

internal actual fun localeConventions(languageTag: String): LocaleConventions? {
  val locale = Locale.forLanguageTag(languageTag)
  if (locale.language.isEmpty()) return null
  val symbols = DecimalFormatSymbols.getInstance(locale)
  return LocaleConventions(
    datePattern =
      DateTimeFormatterBuilder.getLocalizedDateTimePattern(
        SHORT,
        null,
        IsoChronology.INSTANCE,
        locale,
      ),
    groupingSeparator = symbols.groupingSeparator,
    decimalSeparator = symbols.decimalSeparator,
    country = locale.country,
    firstDayOfWeek = WeekFields.of(locale).firstDayOfWeek.value,
  )
}

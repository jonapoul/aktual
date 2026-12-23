package aktual.budget.list.vm

import platform.Foundation.NSCalendar
import platform.Foundation.NSCalendarIdentifierGregorian
import platform.Foundation.NSDateFormatter
import platform.Foundation.NSDateFormatterNoStyle
import platform.Foundation.NSDateFormatterShortStyle
import platform.Foundation.NSLocale
import platform.Foundation.NSNumberFormatter
import platform.Foundation.NSNumberFormatterDecimalStyle
import platform.Foundation.countryCode
import platform.Foundation.languageCode

internal actual fun localeConventions(languageTag: String): LocaleConventions? {
  val locale = NSLocale(localeIdentifier = languageTag)
  if (locale.languageCode.isEmpty()) return null

  val calendar = NSCalendar(calendarIdentifier = NSCalendarIdentifierGregorian)
  calendar.locale = locale
  val dates =
    NSDateFormatter().apply {
      this.locale = locale
      this.calendar = calendar
      dateStyle = NSDateFormatterShortStyle
      timeStyle = NSDateFormatterNoStyle
    }
  val numbers =
    NSNumberFormatter().apply {
      this.locale = locale
      numberStyle = NSNumberFormatterDecimalStyle
    }
  return LocaleConventions(
    datePattern = dates.dateFormat,
    groupingSeparator = numbers.groupingSeparator.first(),
    decimalSeparator = numbers.decimalSeparator.first(),
    country = locale.countryCode.orEmpty(),
    // Foundation counts from 1 for Sunday
    firstDayOfWeek = (calendar.firstWeekday.toInt() + DAYS_IN_WEEK - 2) % DAYS_IN_WEEK + 1,
  )
}

private const val DAYS_IN_WEEK = 7

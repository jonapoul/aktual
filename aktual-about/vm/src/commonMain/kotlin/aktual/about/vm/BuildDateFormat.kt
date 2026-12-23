package aktual.about.vm

import kotlinx.datetime.UtcOffset
import kotlinx.datetime.format.DateTimeComponents
import kotlinx.datetime.format.char
import kotlinx.datetime.format.optional

// RFC 1123, like "Tue, 3 Jun 2008 11:05:00 GMT". The library's own RFC_1123 leaves out zero seconds
internal val BuildDateFormat = DateTimeComponents.Format {
  dayOfWeek(ENGLISH_ABBREVIATED)
  chars(", ")
  day(NONE)
  char(' ')
  monthName(ENGLISH_ABBREVIATED)
  char(' ')
  year()
  char(' ')
  hour()
  char(':')
  minute()
  char(':')
  second()
  char(' ')
  optional("GMT") { offset(UtcOffset.Formats.FOUR_DIGITS) }
}

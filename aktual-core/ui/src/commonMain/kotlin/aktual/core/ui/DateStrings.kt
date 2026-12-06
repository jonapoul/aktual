@file:Suppress("ComposeUnstableReceiver")

package aktual.core.ui

import aktual.budget.model.DateFormat
import aktual.core.l10n.Strings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import kotlinx.datetime.YearMonth
import kotlinx.datetime.format.DateTimeFormat
import kotlinx.datetime.format.char

// E.g. "Mar 14, 2027", or "14 Mar 2027" when the date format puts the day first
@Composable
fun LocalDate.stringShort(format: DateFormat = LocalDateFormat.current): String {
  val month = month.stringShort()
  return when (format) {
    DateFormat.MmDdYyyy,
    DateFormat.MmDdYyyyDot -> "$month $day, $year"
    DateFormat.DdMmYyyy,
    DateFormat.YyyyMmDd,
    DateFormat.DdMmYyyyDot,
    DateFormat.DdMmYyyyDash -> "$day $month $year"
  }
}

@Composable
fun YearMonth.stringLong(): String {
  val month = month.stringLong()
  return "$month $year"
}

@Composable
fun YearMonth.stringShort(): String {
  val month = month.stringShort()
  return "$month $year"
}

@Composable
fun DayOfWeek.stringInitial() =
  when (this) {
    MONDAY -> Strings.weekMon
    TUESDAY -> Strings.weekTue
    WEDNESDAY -> Strings.weekWed
    THURSDAY -> Strings.weekThu
    FRIDAY -> Strings.weekFri
    SATURDAY -> Strings.weekSat
    SUNDAY -> Strings.weekSun
  }

@Composable
fun DayOfWeek.stringShort() =
  when (this) {
    MONDAY -> Strings.weekMonShort
    TUESDAY -> Strings.weekTueShort
    WEDNESDAY -> Strings.weekWedShort
    THURSDAY -> Strings.weekThuShort
    FRIDAY -> Strings.weekFriShort
    SATURDAY -> Strings.weekSatShort
    SUNDAY -> Strings.weekSunShort
  }

@Composable
fun DayOfWeek.stringLong() =
  when (this) {
    MONDAY -> Strings.weekMonday
    TUESDAY -> Strings.weekTuesday
    WEDNESDAY -> Strings.weekWednesday
    THURSDAY -> Strings.weekThursday
    FRIDAY -> Strings.weekFriday
    SATURDAY -> Strings.weekSaturday
    SUNDAY -> Strings.weekSunday
  }

@Composable
fun Month.stringShort() =
  when (this) {
    JANUARY -> Strings.monthJanShort
    FEBRUARY -> Strings.monthFebShort
    MARCH -> Strings.monthMarShort
    APRIL -> Strings.monthAprShort
    MAY -> Strings.monthMayShort
    JUNE -> Strings.monthJunShort
    JULY -> Strings.monthJulShort
    AUGUST -> Strings.monthAugShort
    SEPTEMBER -> Strings.monthSepShort
    OCTOBER -> Strings.monthOctShort
    NOVEMBER -> Strings.monthNovShort
    DECEMBER -> Strings.monthDecShort
  }

@Composable
fun Month.stringLong() =
  when (this) {
    JANUARY -> Strings.monthJanLong
    FEBRUARY -> Strings.monthFebLong
    MARCH -> Strings.monthMarLong
    APRIL -> Strings.monthAprLong
    MAY -> Strings.monthMayLong
    JUNE -> Strings.monthJunLong
    JULY -> Strings.monthJulLong
    AUGUST -> Strings.monthAugLong
    SEPTEMBER -> Strings.monthSepLong
    OCTOBER -> Strings.monthOctLong
    NOVEMBER -> Strings.monthNovLong
    DECEMBER -> Strings.monthDecLong
  }

@Stable
fun DateFormat.formatter(): DateTimeFormat<LocalDate> =
  when (this) {
    DateFormat.MmDdYyyy -> MmDdYyyy
    DateFormat.DdMmYyyy -> DdMmYyyy
    DateFormat.YyyyMmDd -> YyyyMmDd
    DateFormat.MmDdYyyyDot -> MmDdYyyyDot
    DateFormat.DdMmYyyyDot -> DdMmYyyyDot
    DateFormat.DdMmYyyyDash -> DdMmYyyyDash
  }

private val MmDdYyyy = LocalDate.Format {
  monthNumber()
  char('/')
  day()
  char('/')
  year()
}
private val DdMmYyyy = LocalDate.Format {
  day()
  char('/')
  monthNumber()
  char('/')
  year()
}
private val YyyyMmDd = LocalDate.Format {
  year()
  char('-')
  monthNumber()
  char('-')
  day()
}
private val MmDdYyyyDot = LocalDate.Format {
  monthNumber()
  char('.')
  day()
  char('.')
  year()
}
private val DdMmYyyyDot = LocalDate.Format {
  day()
  char('.')
  monthNumber()
  char('.')
  year()
}
private val DdMmYyyyDash = LocalDate.Format {
  day()
  char('-')
  monthNumber()
  char('-')
  year()
}

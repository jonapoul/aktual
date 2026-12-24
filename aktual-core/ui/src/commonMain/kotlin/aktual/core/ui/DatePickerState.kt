package aktual.core.ui

import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerState
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import kotlin.time.Duration.Companion.days
import kotlinx.datetime.LocalDate

/** Material3's own `LocalDate` versions of these only exist on the JVM. */
@Composable
fun rememberLocalDatePickerState(
  initialDate: LocalDate?,
  yearRange: IntRange = DatePickerDefaults.YearRange,
  selectableDates: SelectableDates = DatePickerDefaults.AllDates,
): DatePickerState =
  rememberDatePickerState(
    initialSelectedDateMillis = initialDate?.toUtcMillis(),
    yearRange = yearRange,
    selectableDates = selectableDates,
  )

val DatePickerState.selectedLocalDate: LocalDate?
  get() = selectedDateMillis?.let(::utcMillisToLocalDate)

/** Only allows [min] and later. Keep it in a top-level val so the picker gets the same instance. */
class DatesFrom(private val min: LocalDate) : SelectableDates {
  override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis >= min.toUtcMillis()

  override fun isSelectableYear(year: Int) = year >= min.year
}

// The picker holds each date as its midnight in UTC
internal fun LocalDate.toUtcMillis(): Long = toEpochDays() * DAY_MILLIS

internal fun utcMillisToLocalDate(millis: Long): LocalDate =
  LocalDate.fromEpochDays(millis.floorDiv(DAY_MILLIS))

private val DAY_MILLIS = 1.days.inWholeMilliseconds

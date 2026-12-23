package aktual.core.ui

import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.Test
import kotlinx.datetime.LocalDate

class DatePickerStateTest {
  @Test
  fun `Date to millis`() {
    assertThat(LocalDate(1970, 1, 1).toUtcMillis()).isEqualTo(0L)
    assertThat(LocalDate(2026, 12, 23).toUtcMillis()).isEqualTo(1_797_984_000_000L)
    assertThat(LocalDate(1969, 12, 31).toUtcMillis()).isEqualTo(-86_400_000L)
  }

  @Test
  fun `Millis to date`() {
    assertThat(utcMillisToLocalDate(1_797_984_000_000L)).isEqualTo(LocalDate(2026, 12, 23))
    assertThat(utcMillisToLocalDate(1_798_070_399_999L)).isEqualTo(LocalDate(2026, 12, 23))
    assertThat(utcMillisToLocalDate(-1L)).isEqualTo(LocalDate(1969, 12, 31))
  }
}

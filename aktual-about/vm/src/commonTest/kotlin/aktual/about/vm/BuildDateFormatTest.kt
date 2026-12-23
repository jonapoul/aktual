package aktual.about.vm

import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.Test
import kotlin.time.Instant
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.format
import kotlinx.datetime.offsetIn

// The same text as java.time's RFC_1123_DATE_TIME
class BuildDateFormatTest {
  @Test
  fun `In GMT`() {
    assertThat(format("2008-06-03T11:05:30Z", "UTC")).isEqualTo("Tue, 3 Jun 2008 11:05:30 GMT")
  }

  @Test
  fun `Keeps zero seconds`() {
    assertThat(format("2026-12-23T00:00:00Z", "UTC")).isEqualTo("Wed, 23 Dec 2026 00:00:00 GMT")
  }

  @Test
  fun `In another time zone`() {
    assertThat(format("2008-06-03T23:05:30Z", "Europe/London"))
      .isEqualTo("Wed, 4 Jun 2008 00:05:30 +0100")
    assertThat(format("2008-01-03T01:05:30Z", "America/New_York"))
      .isEqualTo("Wed, 2 Jan 2008 20:05:30 -0500")
  }

  private fun format(time: String, zone: String): String {
    val instant = Instant.parse(time)
    return instant.format(BuildDateFormat, instant.offsetIn(TimeZoneContext.System.get(zone)))
  }
}

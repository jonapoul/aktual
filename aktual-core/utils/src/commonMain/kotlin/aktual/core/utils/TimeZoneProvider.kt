package aktual.core.utils

import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext

fun interface TimeZoneProvider {
  fun get(): TimeZone

  companion object {
    val Default: TimeZoneProvider = TimeZoneProvider { TimeZoneContext.System.currentTimeZone() }
  }
}

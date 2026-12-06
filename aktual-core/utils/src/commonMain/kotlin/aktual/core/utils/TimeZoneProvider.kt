package aktual.core.utils

import kotlinx.datetime.TimeZone

fun interface TimeZoneProvider {
  fun get(): TimeZone

  companion object {
    val Default: TimeZoneProvider = TimeZoneProvider { TimeZone.currentSystemDefault() }
  }
}

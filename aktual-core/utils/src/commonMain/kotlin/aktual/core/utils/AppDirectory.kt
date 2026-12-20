package aktual.core.utils

import okio.Path

fun interface AppDirectory {
  fun get(): Path

  operator fun div(path: String): Path = get() / path
}

fun AppDirectory.preferencesFile(): Path = this / "settings.preferences_pb"

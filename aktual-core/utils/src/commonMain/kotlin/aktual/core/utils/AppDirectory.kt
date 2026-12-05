package aktual.core.utils

import okio.Path

fun interface AppDirectory {
  fun get(): Path
}

fun AppDirectory.preferencesFile(): Path = get() / "settings.preferences_pb"

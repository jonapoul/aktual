package aktual.core.utils

import okio.Source

fun interface Assets {
  fun open(name: String): Source
}

package aktual.budget.db

import okio.ByteString

/** The checksum used in zip files. Okio has one but keeps it internal. */
internal class Crc32 {
  private var state = -1

  val value: Int
    get() = state.inv()

  fun update(bytes: ByteString) {
    for (i in 0 until bytes.size) {
      state = TABLE[(state xor bytes[i].toInt()) and 0xFF] xor (state ushr 8)
    }
  }

  private companion object {
    const val POLYNOMIAL = 0xEDB88320.toInt()

    val TABLE =
      IntArray(256) { index ->
        (0 until 8).fold(index) { crc, _ ->
          if (crc and 1 == 1) (crc ushr 1) xor POLYNOMIAL else crc ushr 1
        }
      }
  }
}

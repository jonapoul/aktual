package aktual.budget.db

import okio.ByteString

/** The checksum used in zip files. Okio has one but keeps it internal. */
internal class Crc32 {
  private var state = -1

  val value: Int
    get() = state.inv()

  fun update(bytes: ByteString) {
    for (i in 0 until bytes.size) {
      val index = state xor bytes[i].toInt() and BYTE_MASK
      state = TABLE[index] xor (state ushr Byte.SIZE_BITS)
    }
  }

  private companion object {
    const val BYTE_MASK = 0xFF
    const val POLYNOMIAL = 0xEDB88320.toInt()

    val TABLE =
      IntArray(BYTE_MASK + 1) { index ->
        (0 until Byte.SIZE_BITS).fold(index) { crc, _ ->
          if (crc and 1 == 1) crc ushr 1 xor POLYNOMIAL else crc ushr 1
        }
      }
  }
}

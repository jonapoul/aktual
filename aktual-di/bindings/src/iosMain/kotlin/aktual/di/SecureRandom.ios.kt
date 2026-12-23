package aktual.di

import kotlin.random.Random
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.convert
import kotlinx.cinterop.usePinned
import platform.Security.SecRandomCopyBytes
import platform.Security.errSecSuccess
import platform.Security.kSecRandomDefault

internal actual fun secureRandom(): Random = IosSecureRandom

private object IosSecureRandom : Random() {
  override fun nextBits(bitCount: Int): Int {
    if (bitCount == 0) return 0
    val bits =
      nextBytes(Int.SIZE_BYTES).fold(0) { acc, byte -> acc shl 8 or (byte.toInt() and 0xFF) }
    return bits ushr Int.SIZE_BITS - bitCount
  }

  @OptIn(ExperimentalForeignApi::class)
  override fun nextBytes(array: ByteArray, fromIndex: Int, toIndex: Int): ByteArray {
    require(fromIndex in 0..toIndex && toIndex <= array.size) {
      "Range $fromIndex..<$toIndex is outside an array of ${array.size}"
    }
    if (fromIndex == toIndex) return array
    val status = array.usePinned { pinned ->
      SecRandomCopyBytes(
        kSecRandomDefault,
        (toIndex - fromIndex).convert(),
        pinned.addressOf(fromIndex),
      )
    }
    check(status == errSecSuccess) { "Failed generating random bytes: $status" }
    return array
  }
}

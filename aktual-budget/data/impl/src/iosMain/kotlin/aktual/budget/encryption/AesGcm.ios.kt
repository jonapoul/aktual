package aktual.budget.encryption

import dev.whyoleg.cryptography.CryptographyProvider
import dev.whyoleg.cryptography.DelicateCryptographyApi
import dev.whyoleg.cryptography.algorithms.AES
import dev.whyoleg.cryptography.operations.IvAuthenticatedCipher
import dev.whyoleg.cryptography.providers.cryptokit.CryptoKit

// Passing our own IV is marked delicate because reusing one is unsafe. encryptToSink makes a new
// random one each time
@OptIn(DelicateCryptographyApi::class)
internal actual fun aesGcmEncrypt(key: ByteArray, iv: ByteArray, plaintext: ByteArray): ByteArray =
  cipher(key).encryptWithIvBlocking(iv, plaintext)

@OptIn(DelicateCryptographyApi::class)
internal actual fun aesGcmDecrypt(key: ByteArray, iv: ByteArray, ciphertext: ByteArray): ByteArray =
  cipher(key).decryptWithIvBlocking(iv, ciphertext)

// The tag size defaults to 16 bytes, the same as AUTH_TAG_SIZE
private fun cipher(key: ByteArray): IvAuthenticatedCipher =
  CryptographyProvider.CryptoKit.get(AES.GCM)
    .keyDecoder()
    .decodeFromByteArrayBlocking(AES.Key.Format.RAW, key)
    .cipher()

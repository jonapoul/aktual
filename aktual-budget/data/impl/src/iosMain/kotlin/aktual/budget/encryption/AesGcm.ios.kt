package aktual.budget.encryption

// CommonCrypto has no public AES-GCM, only CryptoKit does and that's Swift-only
internal actual fun aesGcmEncrypt(key: ByteArray, iv: ByteArray, plaintext: ByteArray): ByteArray =
  error("Encryption isn't supported on iOS yet")

internal actual fun aesGcmDecrypt(key: ByteArray, iv: ByteArray, ciphertext: ByteArray): ByteArray =
  error("Decryption isn't supported on iOS yet")

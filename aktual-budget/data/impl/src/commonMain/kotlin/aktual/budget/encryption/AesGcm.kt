package aktual.budget.encryption

/** Returns the encrypted [plaintext] followed by its [AUTH_TAG_SIZE] byte tag. */
internal expect fun aesGcmEncrypt(key: ByteArray, iv: ByteArray, plaintext: ByteArray): ByteArray

/**
 * Decrypts what [aesGcmEncrypt] returned. Throws if the key is wrong or the content was changed.
 */
internal expect fun aesGcmDecrypt(key: ByteArray, iv: ByteArray, ciphertext: ByteArray): ByteArray

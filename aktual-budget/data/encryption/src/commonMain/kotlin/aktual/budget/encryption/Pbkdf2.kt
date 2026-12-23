package aktual.budget.encryption

/** Derives a key of [keySize] bytes from [password], encoded as UTF-8. */
internal expect fun pbkdf2Sha512(
  password: String,
  salt: ByteArray,
  iterations: Int,
  keySize: Int,
): ByteArray

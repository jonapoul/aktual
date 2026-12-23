package aktual.di

import java.security.SecureRandom
import kotlin.random.Random
import kotlin.random.asKotlinRandom

internal actual fun secureRandom(): Random = SecureRandom.getInstanceStrong().asKotlinRandom()

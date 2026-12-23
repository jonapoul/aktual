package aktual.di

import kotlin.random.Random

/** Safe for generating encryption keys and IVs, unlike [Random.Default]. */
internal expect fun secureRandom(): Random

package aktual.core.model

import kotlin.math.PI

fun Double.toRadians(): Double = this * (PI / HALF_TURN)

fun Double.toDegrees(): Double = this * (HALF_TURN / PI)

private const val HALF_TURN = 180.0

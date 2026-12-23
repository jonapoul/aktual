package aktual.core.model

actual fun Double.toFixed(decimalPlaces: Int): String = "%.${decimalPlaces}f".format(this)

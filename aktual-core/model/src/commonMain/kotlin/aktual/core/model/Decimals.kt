package aktual.core.model

/** With the user's decimal separator, like "1.50" or "1,50". Halves round away from zero. */
expect fun Double.toFixed(decimalPlaces: Int): String

// Through its own shortest string, so that 0.35f rounds as 0.35 instead of 0.3499999940395355
fun Float.toFixed(decimalPlaces: Int): String = toString().toDouble().toFixed(decimalPlaces)

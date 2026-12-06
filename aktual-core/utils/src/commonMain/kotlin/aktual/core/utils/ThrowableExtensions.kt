package aktual.core.utils

fun Throwable.requireMessage(): String = message ?: "unknown error"

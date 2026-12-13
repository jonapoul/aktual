package aktual.core.utils

fun String.capitalized(): String = replaceFirstChar { it.titlecase() }

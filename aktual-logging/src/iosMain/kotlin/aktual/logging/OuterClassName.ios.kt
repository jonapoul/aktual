package aktual.logging

// Nested classes are named like "aktual.logging.Outer.Inner". Anonymous and local ones have no name
@PublishedApi
internal actual fun Any.outerClassName(): String =
  this::class.qualifiedName?.split('.')?.firstOrNull { it.first().isUpperCase() } ?: "Aktual"

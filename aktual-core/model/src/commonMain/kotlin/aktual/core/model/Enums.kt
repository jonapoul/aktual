package aktual.core.model

import kotlin.reflect.KClass

inline fun <reified E : Enum<E>> KClass<E>.parseOrNull(string: String): E? =
  enumValues<E>().firstOrNull { it.toString() == string }

inline fun <reified E : Enum<E>> KClass<E>.parse(string: String): E =
  parseOrNull(string) ?: error("No ${E::class.qualifiedName} matching '$string'")

inline fun <reified E : Enum<E>> KClass<E>.parseOrNull(int: Int): E? =
  enumValues<E>().firstOrNull { it.ordinal == int }

inline fun <reified E : Enum<E>> KClass<E>.parse(int: Int): E =
  parseOrNull(int) ?: error("No ${E::class.qualifiedName} with ordinal '$int'")

inline fun <reified E : Enum<E>> KClass<E>.parseOrNull(long: Long): E? = parseOrNull(long.toInt())

inline fun <reified E : Enum<E>> KClass<E>.parse(long: Long): E = parse(long.toInt())

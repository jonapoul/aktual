package aktual.prefs

import aktual.budget.model.SerializableByString

interface Translator<Encoded, Decoded> {
  fun encode(value: Decoded): Encoded

  // null falls back to the preference's default
  fun decode(value: Encoded): Decoded?
}

inline fun <reified E : Enum<E>> enumOrdinalTranslator() =
  object : Translator<Int, E> {
    override fun encode(value: E): Int = value.ordinal

    override fun decode(value: Int): E? = enumValues<E>().getOrNull(value)
  }

internal inline fun <reified E : Enum<E>> enumNameTranslator() =
  object : Translator<String, E> {
    override fun encode(value: E): String = value.name

    override fun decode(value: String): E? = enumValues<E>().firstOrNull { it.name == value }
  }

internal inline fun <reified E> enumStringTranslator() where E : Enum<E>, E : SerializableByString =
  object : Translator<String, E> {
    override fun encode(value: E): String = value.value

    override fun decode(value: String): E? = enumValues<E>().firstOrNull { it.value == value }
  }

internal inline fun <reified T : Any> toStringTranslator(
  crossinline constructor: (String) -> T,
  crossinline encode: (T) -> String = { it.toString() },
) =
  object : Translator<String, T> {
    override fun encode(value: T): String = encode(value)

    override fun decode(value: String): T = constructor(value)
  }

internal class NoOpTranslator<T> : Translator<T, T> {
  override fun encode(value: T): T = value

  override fun decode(value: T): T = value
}

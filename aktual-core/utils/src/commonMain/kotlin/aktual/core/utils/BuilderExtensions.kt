package aktual.core.utils

inline fun <B> B.ifTrue(condition: Boolean, action: B.() -> B): B =
  if (condition) this.action() else this

inline fun <B> B.ifFalse(condition: Boolean, action: B.() -> B): B =
  if (!condition) this.action() else this

inline fun <B, Value> B.ifNotNull(value: Value?, action: B.(Value) -> B): B =
  if (value != null) this.action(value) else this

inline fun <B, Value> B.ifNull(value: Value?, action: B.() -> B): B =
  if (value == null) this.action() else this

inline fun <B, T> B.ifEquals(value1: T?, value2: T?, action: B.() -> B): B =
  ifTrue(condition = value1 == value2, action)

inline fun <B, T> B.ifNotEquals(value1: T?, value2: T?, action: B.() -> B): B =
  ifTrue(condition = value1 != value2, action)

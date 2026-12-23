package aktual.budget.formula

// Foundation's formatters don't round the exact binary value half up like JavaScript does
internal actual fun jsToFixed(value: Double, digits: Int): String =
  error("Fixed decimals aren't supported on iOS yet")

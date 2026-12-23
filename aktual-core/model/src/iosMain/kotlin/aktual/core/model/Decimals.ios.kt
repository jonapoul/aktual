package aktual.core.model

import platform.Foundation.NSNumber
import platform.Foundation.NSNumberFormatter
import platform.Foundation.NSNumberFormatterDecimalStyle
import platform.Foundation.NSNumberFormatterRoundHalfUp
import platform.Foundation.numberWithDouble

actual fun Double.toFixed(decimalPlaces: Int): String {
  val formatter =
    NSNumberFormatter().apply {
      numberStyle = NSNumberFormatterDecimalStyle
      roundingMode = NSNumberFormatterRoundHalfUp
      usesGroupingSeparator = false
      minimumFractionDigits = decimalPlaces.toULong()
      maximumFractionDigits = decimalPlaces.toULong()
    }
  return checkNotNull(formatter.stringFromNumber(NSNumber.numberWithDouble(this)))
}

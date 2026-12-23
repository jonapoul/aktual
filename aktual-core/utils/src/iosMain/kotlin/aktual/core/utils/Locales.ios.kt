package aktual.core.utils

import platform.Foundation.NSLocale
import platform.Foundation.countryCode
import platform.Foundation.currentLocale
import platform.Foundation.localizedStringForCountryCode
import platform.Foundation.preferredLanguages

actual fun defaultLanguageTag(): String = NSLocale.preferredLanguages.first() as String

actual fun defaultCountry(): String = NSLocale.currentLocale.countryCode.orEmpty()

actual fun countryName(code: String): String =
  NSLocale.currentLocale.localizedStringForCountryCode(code).orEmpty()

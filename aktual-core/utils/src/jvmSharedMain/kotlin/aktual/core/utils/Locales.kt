package aktual.core.utils

import java.util.Locale

actual fun defaultLanguageTag(): String = Locale.getDefault().toLanguageTag()

actual fun defaultCountry(): String = Locale.getDefault().country

actual fun countryName(code: String): String =
  Locale.Builder().setRegion(code).build().displayCountry

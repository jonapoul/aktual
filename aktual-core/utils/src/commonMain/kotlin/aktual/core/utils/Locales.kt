package aktual.core.utils

/** The user's language as a BCP 47 tag, like "en-GB" */
expect fun defaultLanguageTag(): String

/** The user's country as an ISO code, like "GB", or empty if it isn't known */
expect fun defaultCountry(): String

/** The country's name in the user's language, or empty if there isn't one for the ISO [code] */
expect fun countryName(code: String): String

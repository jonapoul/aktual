package aktual.test

import aktual.budget.model.Currency
import aktual.budget.model.CurrencySymbolPosition
import aktual.budget.model.DateFormat
import aktual.budget.model.FirstDayOfWeek
import aktual.budget.model.NumberFormat
import aktual.prefs.BudgetFormatPreferences

class FakeBudgetFormatPreferences(
  numberFormat: NumberFormat = Default,
  hideFraction: Boolean = false,
  currency: Currency = None,
  symbolPosition: CurrencySymbolPosition = Default,
  spaceBetweenAmountAndSymbol: Boolean = false,
  dateFormat: DateFormat = Default,
  firstDayOfWeek: FirstDayOfWeek = Default,
  isPrivacyEnabled: Boolean = false,
) : BudgetFormatPreferences {
  override val numberFormat = InMemoryPreference(numberFormat)
  override val hideFraction = InMemoryPreference(hideFraction)
  override val currency = InMemoryPreference(currency)
  override val symbolPosition = InMemoryPreference(symbolPosition)
  override val spaceBetweenAmountAndSymbol = InMemoryPreference(spaceBetweenAmountAndSymbol)
  override val dateFormat = InMemoryPreference(dateFormat)
  override val firstDayOfWeek = InMemoryPreference(firstDayOfWeek)
  override val isPrivacyEnabled = InMemoryPreference(isPrivacyEnabled)

  override suspend fun changeCurrency(currency: Currency) = this.currency.set(currency)
}

package aktual.budget.model

import aktual.test.isEqualToList
import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.Test

class AmountTest {
  private val Double.amount
    get() = Amount(this)

  private fun Amount.toString(
    format: NumberFormat = CommaDot,
    hideFraction: Boolean = false,
    includeSign: Boolean = false,
    isPrivacyEnabled: Boolean = false,
  ) =
    toString(
      numberFormatConfig = NumberFormatConfig(format, hideFraction),
      currencyConfig = CurrencyConfig(None, BeforeAmount, false),
      includeSign = includeSign,
      isPrivacyEnabled = isPrivacyEnabled,
    )

  @Test
  fun `Hide fraction`() {
    assertThat(123.45.amount.toString(hideFraction = true)).isEqualTo("123")
    assertThat(1234.56.amount.toString(format = ApostropheDot, hideFraction = true))
      .isEqualTo("1’235")
  }

  @Test
  fun `Hiding the fraction rounds halves to even`() {
    val rounded =
      listOf(0.49, 0.5, 0.51, 1.5, 2.5, -1.5, 999.5, 1_000_000.5).map {
        it.amount.toString(hideFraction = true)
      }
    assertThat(rounded).isEqualToList("0", "0", "1", "2", "2", "-2", "1,000", "1,000,000")
  }

  @Test
  fun `Groups thousands`() {
    val grouped =
      listOf(0.0, 0.05, -0.05, 999.99, 1000.0, -12_345.6, 123_456.7, 1_234_567.89).map {
        it.amount.toString(format = CommaDot)
      }
    assertThat(grouped)
      .isEqualToList(
        "0.00",
        "0.05",
        "-0.05",
        "999.99",
        "1,000.00",
        "-12,345.60",
        "123,456.70",
        "1,234,567.89",
      )
  }

  @Test
  fun `Plain string has no grouping`() {
    assertThat(Amount(123_456L).toString()).isEqualTo("1234.56")
    assertThat(Amount(-5L).toString()).isEqualTo("-0.05")
    assertThat(Amount(123_456_789L).toString()).isEqualTo("1234567.89")
  }

  @Test
  fun `Indian grouping`() {
    assertThat(999.0.amount.toString(format = CommaDotIn)).isEqualTo("999.00")
    assertThat(1234.5.amount.toString(format = CommaDotIn)).isEqualTo("1,234.50")
    assertThat(123_456.0.amount.toString(format = CommaDotIn)).isEqualTo("1,23,456.00")
    assertThat(12_345_678.0.amount.toString(format = CommaDotIn)).isEqualTo("1,23,45,678.00")
  }

  @Test
  fun `Space comma`() {
    assertThat(123.0.amount.toString(format = SpaceComma)).isEqualTo("123,00")
    assertThat(123.45.amount.toString(format = SpaceComma)).isEqualTo("123,45")
    assertThat(1234.56.amount.toString(format = SpaceComma)).isEqualTo("1${WEIRD_SPACE}234,56")
  }

  @Test
  fun `Dot comma`() {
    assertThat(123.0.amount.toString(format = DotComma)).isEqualTo("123,00")
    assertThat(123.45.amount.toString(format = DotComma)).isEqualTo("123,45")
    assertThat(1234.56.amount.toString(format = DotComma)).isEqualTo("1.234,56")
    assertThat(123_456_789.0.amount.toString(format = DotComma)).isEqualTo("123.456.789,00")
  }

  @Test
  fun `Privacy mask is the same for every amount`() {
    assertThat(0.0.amount.toString(isPrivacyEnabled = true)).isEqualTo("•••••")
    assertThat(123.45.amount.toString(isPrivacyEnabled = true)).isEqualTo("•••••")
    assertThat((-1234.56).amount.toString(isPrivacyEnabled = true)).isEqualTo("•••••")
    assertThat(123_456_789.0.amount.toString(isPrivacyEnabled = true)).isEqualTo("•••••")
  }

  @Test
  fun `Privacy mask hides the sign`() {
    assertThat(123.45.amount.toString(includeSign = true, isPrivacyEnabled = true))
      .isEqualTo("•••••")
  }

  @Test
  fun `Privacy mask keeps the currency symbol`() {
    val amount = 123.45.amount
    assertThat(amount.toString(currency = CurrencyConfig(PoundSterling, BeforeAmount, false)))
      .isEqualTo("£•••••")
    assertThat(amount.toString(currency = CurrencyConfig(PoundSterling, AfterAmount, true)))
      .isEqualTo("••••• £")
  }

  @Test
  fun `Zero-decimal currencies keep two implied decimals and only change the display`() {
    val yen = CurrencyConfig(JapaneseYen, BeforeAmount, false)
    assertThat(Amount(150_000L).formatted(yen)).isEqualTo("¥1,500")
    assertThat(Amount(150_000L).toDouble()).isEqualTo(1500.0)
  }

  @Test
  fun `Format upstream v26_11 currencies`() {
    val amount = 1234567.89.amount
    assertThat(amount.formattedIn(SouthAfricanRand))
      .isEqualTo("R1${WEIRD_SPACE}234${WEIRD_SPACE}567,89")
    assertThat(567.89.amount.formattedIn(BangladeshiTaka)).isEqualTo("৳567.89")
    assertThat(amount.formattedIn(NorwegianKrone))
      .isEqualTo("1${WEIRD_SPACE}234${WEIRD_SPACE}567,89kr")
    assertThat(amount.formattedIn(TanzanianShilling)).isEqualTo("TSh1,234,567.89")
    assertThat(amount.formattedIn(SwissFranc)).isEqualTo("CHF1’234’567.89")
  }

  private fun Amount.formattedIn(currency: Currency) =
    toString(
      numberFormatConfig = NumberFormatConfig(currency.numberFormat, hideFraction = false),
      currencyConfig = CurrencyConfig(currency, currency.symbolPosition, includeSpace = false),
      includeSign = false,
      isPrivacyEnabled = false,
    )

  private fun Amount.formatted(currencyConfig: CurrencyConfig) =
    toString(
      numberFormatConfig = NumberFormatConfig(CommaDot, hideFraction = false),
      currencyConfig = currencyConfig,
      includeSign = false,
      isPrivacyEnabled = false,
    )

  private fun Amount.toString(currency: CurrencyConfig) =
    toString(
      numberFormatConfig = NumberFormatConfig(CommaDot, hideFraction = false),
      currencyConfig = currency,
      includeSign = false,
      isPrivacyEnabled = true,
    )

  @Test
  fun `Sum amounts`() {
    assertThat(listOf(1.5.amount, (-0.25).amount, 2.0.amount).sum()).isEqualTo(3.25.amount)
    assertThat(emptyList<Amount>().sum()).isEqualTo(Zero)
  }

  @Test
  fun `Sum amounts by selector`() {
    assertThat(listOf(1.0, 2.5).sumOf { it.amount }).isEqualTo(3.5.amount)
    assertThat(emptyList<Double>().sumOf { it.amount }).isEqualTo(Zero)
  }

  private companion object {
    const val WEIRD_SPACE = '\u00A0'
  }
}

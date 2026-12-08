package aktual.budget.model

import assertk.assertThat
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import kotlin.test.Test

class AmountInputTest {
  @Test
  fun `Blank input is zero`() {
    assertThat(parseAmountInput("")).isEqualTo(Amount(0L))
    assertThat(parseAmountInput("  ")).isEqualTo(Amount(0L))
  }

  @Test
  fun `Input reads the last separator as the decimal point`() {
    assertThat(parseAmountInput("1,200.50")).isEqualTo(Amount(120_050L))
    assertThat(parseAmountInput("1.200,50")).isEqualTo(Amount(120_050L))
  }

  @Test
  fun `Input without digits is rejected`() {
    assertThat(parseAmountInput("abc")).isNull()
  }

  @Test
  fun `Pasted text is read as arithmetic or as a loose amount`() {
    assertThat(parsePastedAmount("1,200.50")).isEqualTo(Amount(120_050L))
    assertThat(parsePastedAmount("-12")).isEqualTo(Amount(-1_200L))
    assertThat(parsePastedAmount("10 + 5")).isEqualTo(Amount(1_500L))
    assertThat(parsePastedAmount("$45.00")).isEqualTo(Amount(4_500L))
  }

  @Test
  fun `Pasted text without an amount is null`() {
    assertThat(parsePastedAmount("")).isNull()
    assertThat(parsePastedAmount("abc")).isNull()
  }

  @Test
  fun `Input text round-trips`() {
    assertThat(Amount(120_050L).toInputText()).isEqualTo("1200.50")
    assertThat(Amount(0L).toInputText()).isEmpty()
  }

  @Test
  fun `Arithmetic follows operator precedence`() {
    assertThat(evaluateAmountInput("100 + 20 × 3")).isEqualTo(Amount(16_000L))
    assertThat(evaluateAmountInput("100 - 20 / 4")).isEqualTo(Amount(9_500L))
    assertThat(evaluateAmountInput("1,200.50+0.50")).isEqualTo(Amount(120_100L))
  }

  @Test
  fun `Arithmetic rounds to the cent`() {
    assertThat(evaluateAmountInput("100 ÷ 3")).isEqualTo(Amount(3_333L))
    assertThat(evaluateAmountInput("200 ÷ 3")).isEqualTo(Amount(6_667L))
  }

  @Test
  fun `Arithmetic allows negatives`() {
    assertThat(evaluateAmountInput("-25")).isEqualTo(Amount(-2_500L))
    assertThat(evaluateAmountInput("10 − 25")).isEqualTo(Amount(-1_500L))
    assertThat(evaluateAmountInput("10 * -2")).isEqualTo(Amount(-2_000L))
  }

  @Test
  fun `Malformed arithmetic is rejected`() {
    assertThat(evaluateAmountInput("10 +")).isNull()
    assertThat(evaluateAmountInput("10 ÷ 0")).isNull()
    assertThat(evaluateAmountInput("10 x 2")).isNull()
    assertThat(evaluateAmountInput("× 2")).isNull()
  }

  @Test
  fun `Blank arithmetic is zero`() {
    assertThat(evaluateAmountInput(" ")).isEqualTo(Amount(0L))
  }

  @Test
  fun `Signed input text keeps the minus`() {
    assertThat(Amount(-120_050L).toSignedInputText()).isEqualTo("-1200.50")
    assertThat(Amount(120_050L).toSignedInputText()).isEqualTo("1200.50")
  }

  @Test
  fun `Zero-decimal currencies still store two implied decimals`() {
    assertThat(parseAmountInput("1500")).isEqualTo(Amount(150_000L))
    assertThat(evaluateAmountInput("1,500")).isEqualTo(Amount(150_000L))
  }

  @Test
  fun `Editing a stored fraction without changes keeps it`() {
    val stored = Amount(150_050L)
    assertThat(parseAmountInput(stored.toInputText())).isEqualTo(stored)
    assertThat(evaluateAmountInput(stored.toSignedInputText())).isEqualTo(stored)
    assertThat(evaluateAmountInput((-stored).toSignedInputText())).isEqualTo(-stored)
  }

  @Test
  fun `Keypad input reads like arithmetic`() {
    assertThat(evaluateKeypadInput("12.34")).isEqualTo(Amount(1_234L))
    assertThat(evaluateKeypadInput("1.5+2,25")).isEqualTo(Amount(375L))
    assertThat(evaluateKeypadInput("")).isEqualTo(Amount(0L))
  }

  @Test
  fun `Keypad input with a second point or a third decimal is a typo`() {
    assertThat(evaluateKeypadInput("12.345")).isNull()
    assertThat(evaluateKeypadInput("1.2.5")).isNull()
    assertThat(evaluateKeypadInput("1.50+2.255")).isNull()
  }

  @Test
  fun `Keypad input leaves out an operator at the end`() {
    assertThat(evaluateKeypadInput("120 +")).isEqualTo(Amount(12_000L))
    assertThat(evaluateKeypadInput("10×−")).isEqualTo(Amount(1_000L))
  }

  @Test
  fun `With a format, a third decimal or a second point is null`() {
    assertThat(evaluateAmountInput("12.345", CommaDot)).isNull()
    assertThat(evaluateAmountInput("1.2.5", CommaDot)).isNull()
    assertThat(evaluateAmountInput("12,345", DotComma)).isNull()
    assertThat(evaluateAmountInput("1,2345", CommaDot)).isNull()
    assertThat(evaluateAmountInput("10 + 1.234", CommaDot)).isNull()
  }

  @Test
  fun `With a format, its thousands separator between groups of three still reads`() {
    assertThat(evaluateAmountInput("1,200", CommaDot)).isEqualTo(Amount(120_000L))
    assertThat(evaluateAmountInput("1,200,000.50", CommaDot)).isEqualTo(Amount(120_000_050L))
    assertThat(evaluateAmountInput("1.200", DotComma)).isEqualTo(Amount(120_000L))
    assertThat(evaluateAmountInput("1.200,50", DotComma)).isEqualTo(Amount(120_050L))
    assertThat(evaluateAmountInput("1,20,000", CommaDot)).isNull()
    assertThat(evaluateAmountInput("1,20,000", CommaDotIn)).isEqualTo(Amount(12_000_000L))
  }

  @Test
  fun `With a format, either separator still works as the decimal point`() {
    assertThat(evaluateAmountInput("12,50", CommaDot)).isEqualTo(Amount(1_250L))
    assertThat(evaluateAmountInput("12.5", DotComma)).isEqualTo(Amount(1_250L))
    assertThat(evaluateAmountInput("-12.", CommaDot)).isEqualTo(Amount(-1_200L))
  }

  @Test
  fun `Without a format, separators are read loosely`() {
    assertThat(evaluateAmountInput("12.345")).isEqualTo(Amount(1_234_500L))
  }
}

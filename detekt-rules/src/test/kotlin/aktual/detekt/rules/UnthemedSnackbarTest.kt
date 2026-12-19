package aktual.detekt.rules

import assertk.Assert
import assertk.assertThat
import assertk.assertions.hasSize
import assertk.assertions.isEmpty
import dev.detekt.api.Finding
import dev.detekt.test.lint
import org.intellij.lang.annotations.Language
import org.junit.jupiter.api.Test

internal class UnthemedSnackbarTest {
  private val rule = UnthemedSnackbar(empty)

  @Test
  fun `reports showSnackbar`() =
    assertThatLinted(
        """
        suspend fun show(host: SnackbarHostState) {
          host.showSnackbar("Saved")
        }
        """
          .trimIndent(),
      )
      .hasSize(1)

  @Test
  fun `reports unqualified showSnackbar`() =
    assertThatLinted(
        """
        suspend fun SnackbarHostState.show() {
          showSnackbar(
            message = "Deleted",
            actionLabel = "Undo",
          )
        }
        """
          .trimIndent(),
      )
      .hasSize(1)

  @Test
  fun `doesn't report themed snackbars`() =
    assertThatLinted(
        """
        suspend fun SnackbarHostState.show() {
          showNoticeSnackbar("Saved")
          showWarningSnackbar("Partly saved")
          showErrorSnackbar("Failed")
        }
        """
          .trimIndent(),
      )
      .isEmpty()

  private fun assertThatLinted(@Language("kotlin") code: String): Assert<List<Finding>> =
    assertThat(rule.lint(code))
}

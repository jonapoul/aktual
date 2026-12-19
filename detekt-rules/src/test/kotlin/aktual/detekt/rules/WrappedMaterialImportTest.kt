package aktual.detekt.rules

import assertk.Assert
import assertk.assertThat
import assertk.assertions.hasSize
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.prop
import assertk.assertions.single
import dev.detekt.api.Finding
import dev.detekt.test.lint
import org.intellij.lang.annotations.Language
import org.junit.jupiter.api.Test

internal class WrappedMaterialImportTest {
  private val rule = WrappedMaterialImport(empty)

  @Test
  fun `reports wrapped material import`() =
    assertThatLinted(
        """
        import androidx.compose.material3.TextButton
        """
          .trimIndent(),
      )
      .single()
      .prop(Finding::message)
      .isEqualTo("Use AktualButton instead of androidx.compose.material3.TextButton")

  @Test
  fun `reports aliased import`() =
    assertThatLinted(
        """
        import androidx.compose.material3.TopAppBar as Bar
        """
          .trimIndent(),
      )
      .hasSize(1)

  @Test
  fun `reports each wrapped import`() =
    assertThatLinted(
        """
        import androidx.compose.material3.CircularProgressIndicator
        import androidx.compose.material3.ModalBottomSheet
        import androidx.compose.material3.Text
        """
          .trimIndent(),
      )
      .hasSize(2)

  @Test
  fun `doesn't report unwrapped material imports`() =
    assertThatLinted(
        """
        import androidx.compose.material3.ButtonDefaults
        import androidx.compose.material3.Icon
        import androidx.compose.material3.Text
        """
          .trimIndent(),
      )
      .isEmpty()

  @Test
  fun `doesn't report same name from another package`() =
    assertThatLinted(
        """
        import androidx.compose.material.TextButton
        import aktual.core.ui.Button
        """
          .trimIndent(),
      )
      .isEmpty()

  private fun assertThatLinted(@Language("kotlin") code: String): Assert<List<Finding>> =
    assertThat(rule.lint(code))
}

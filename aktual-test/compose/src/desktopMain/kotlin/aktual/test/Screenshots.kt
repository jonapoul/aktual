package aktual.test

import aktual.core.ui.MY_PHONE_HEIGHT_DP
import aktual.core.ui.MY_PHONE_WIDTH_DP
import aktual.core.ui.PreviewWithColors
import aktual.theme.Colors
import aktual.theme.DarkColors
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import java.io.File
import org.jetbrains.skia.Image

/**
 * Renders [content] headlessly and saves it as `<name>.png` in [outputDir], by default
 * `build/screenshots` in the module under test. Used to grab images for PR descriptions and the
 * README, not for screenshot testing.
 *
 * With [fitContent], the image is cropped to the content's own size rather than the whole window.
 * [interact] runs before capture, e.g. to click something that opens a sheet.
 */
@OptIn(ExperimentalTestApi::class)
fun screenshot(
  name: String,
  colors: Colors = DarkColors,
  widthDp: Int = MY_PHONE_WIDTH_DP,
  heightDp: Int = MY_PHONE_HEIGHT_DP,
  density: Float = 2f,
  fitContent: Boolean = false,
  interact: ComposeUiTest.() -> Unit = {},
  outputDir: File = File("build/screenshots"),
  content: @Composable () -> Unit,
) {
  runSkikoComposeUiTest(
    size = Size(widthDp * density, heightDp * density),
    density = Density(density),
  ) {
    setContent { PreviewWithColors(colors, Modifier.testTag(CONTENT_TAG), content = content) }
    waitForIdle()
    interact()
    waitForIdle()
    // The whole surface, so dialogs and popups in their own roots are included
    val image = if (fitContent) onNodeWithTag(CONTENT_TAG).captureToImage() else captureToImage()
    val bitmap = image.asSkiaBitmap()
    val bytes = Image.makeFromBitmap(bitmap).encodeToData(PNG)?.bytes
    val file = outputDir.resolve("$name.png").absoluteFile
    file.parentFile.mkdirs()
    file.writeBytes(requireNotNull(bytes) { "Failed encoding $name" })
    @Suppress("ForbiddenMethodCall") println("Saved screenshot: $file")
  }
}

private const val CONTENT_TAG = "screenshot-content"

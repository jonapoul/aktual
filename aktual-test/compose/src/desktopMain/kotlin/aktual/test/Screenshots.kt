@file:Suppress("ForbiddenMethodCall")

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
import androidx.compose.ui.unit.IntSize
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.abs
import org.jetbrains.skia.Image

/**
 * Renders [content] headlessly and saves it as `<name>.png` in [outputDir], by default
 * `build/screenshots` in the module under test. Used to grab images for PR descriptions and the
 * README, not for screenshot testing.
 *
 * With [fitContent], the image is cropped to the content's own size rather than the whole window.
 * [interact] runs before capture, e.g. to click something that opens a sheet. An existing file is
 * kept when no colour channel differs from the new image by more than [tolerance].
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
  tolerance: Int = 0,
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
    val contentNode = onNodeWithTag(CONTENT_TAG)
    // A real Dialog draws in its own root, leaving nothing to crop to
    val hasContentSize = contentNode.fetchSemanticsNode().size != IntSize.Zero
    val image = if (fitContent && hasContentSize) contentNode.captureToImage() else captureToImage()
    val bitmap = image.asSkiaBitmap()
    val bytes = Image.makeFromBitmap(bitmap).encodeToData(PNG)?.bytes
    val file = outputDir.resolve("$name.png").absoluteFile
    val encoded = requireNotNull(bytes) { "Failed encoding $name" }
    if (file.exists() && isWithinTolerance(file.readBytes(), encoded, tolerance)) {
      println("Unchanged screenshot: $file")
    } else {
      file.parentFile.mkdirs()
      file.writeBytes(encoded)
      println("Saved screenshot: $file")
    }
  }
}

private const val CONTENT_TAG = "screenshot-content"

// Anti-aliasing can shift a few channel values between machines, so small differences don't
// count as a change
private fun isWithinTolerance(old: ByteArray, new: ByteArray, tolerance: Int): Boolean {
  if (old.contentEquals(new)) return true
  val a = ImageIO.read(old.inputStream())
  val b = ImageIO.read(new.inputStream())
  val sameSize = a != null && b != null && a.width == b.width && a.height == b.height
  return tolerance > 0 &&
    sameSize &&
    (0 until a.height).all { y ->
      (0 until a.width).all { x -> channelDiff(a.getRGB(x, y), b.getRGB(x, y)) <= tolerance }
    }
}

private fun channelDiff(p: Int, q: Int): Int =
  intArrayOf(0, 8, 16, 24).maxOf { shift -> abs((p shr shift and 0xFF) - (q shr shift and 0xFF)) }

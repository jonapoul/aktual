@file:Suppress("PreviewAnnotationNaming")

package aktual.core.ui

import aktual.theme.Colors
import aktual.theme.DarkColors
import aktual.theme.DefaultColors
import aktual.theme.LightColors
import aktual.theme.MidnightColors
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment.Companion.BottomCenter
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.AndroidUiModes
import androidx.compose.ui.tooling.preview.Devices
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameterProvider

@Preview(
  name = "Portrait",
  showBackground = true,
  uiMode = AndroidUiModes.UI_MODE_NIGHT_UNDEFINED,
  widthDp = MY_PHONE_WIDTH_DP,
  heightDp = MY_PHONE_HEIGHT_DP,
  locale = "en",
)
annotation class PortraitPreview

@Preview(
  name = "Landscape",
  showBackground = true,
  uiMode = AndroidUiModes.UI_MODE_NIGHT_UNDEFINED,
  widthDp = MY_PHONE_HEIGHT_DP,
  heightDp = MY_PHONE_WIDTH_DP,
  locale = "en",
)
annotation class LandscapePreview

@Preview(
  name = "Desktop",
  showBackground = true,
  widthDp = MY_MONITOR_WIDTH_DP,
  heightDp = MY_MONITOR_HEIGHT_DP,
  locale = "en",
)
annotation class DesktopPreview

@Preview(name = "Tablet", showBackground = true, device = Devices.PIXEL_TABLET, locale = "en")
annotation class TabletPreview

/**
 * Leaves a preview out of the preview screenshots that CI checks, e.g. one that only makes sense
 * while animating
 */
@Target(FUNCTION) annotation class NoScreenshot

const val MY_PHONE_WIDTH_DP = 540 // 1080px * 160 / 400dpi
const val MY_PHONE_HEIGHT_DP = 1140 // 2280px * 160 / 400dpi

const val MY_MONITOR_HEIGHT_DP = 1920 // 1440px * 160 / 111dpi
const val MY_MONITOR_WIDTH_DP = 3413 // 2560px × 160 / 111dpi

open class PreviewParameters<T>(protected val data: List<T>) : PreviewParameterProvider<T> {
  private var labels = emptyList<String>()
  override val values: Sequence<T>
    get() = data.asSequence()

  constructor(vararg values: T) : this(values.toList())

  constructor(vararg values: Pair<String, T>) : this(values.map { it.second }) {
    labels = values.map { it.first }
  }

  override fun getDisplayName(index: Int): String? =
    labels.getOrNull(index) ?: data[index]?.toString()
}

@Immutable data class ColorParams<T>(val colors: DefaultColors, val data: T)

open class ColorParamsProvider<T>(collection: List<T>) : PreviewParameterProvider<ColorParams<T>> {
  private val all: List<ColorParams<T>> = collection.flatMap { data ->
    Colors.Defaults.map { type -> ColorParams(type, data) }
  }

  override val values: Sequence<ColorParams<T>>
    get() = all.asSequence()

  constructor(vararg values: T) : this(values.toList())

  override fun getDisplayName(index: Int): String? =
    all.getOrNull(index)?.let { params -> "${prefix(params.colors)}: ${params.data}" }

  private fun prefix(colors: DefaultColors): String =
    when (colors) {
      DarkColors -> "D"
      LightColors -> "L"
      MidnightColors -> "M"
    }
}

class ColorParameters : PreviewParameters<Colors>(Colors.Defaults.toList())

class BooleanColorParameters : ColorParamsProvider<Boolean>(true, false)

@Composable
fun PreviewWithColors(
  colors: Colors,
  modifier: Modifier = Modifier,
  isPrivacyEnabled: Boolean = false,
  isModal: Boolean = false,
  content: @Composable () -> Unit,
) =
  WithCompositionLocals(isPrivacyEnabled = isPrivacyEnabled) {
    AktualTheme(colors) {
      PreviewSurface(colors.previewBackground(isModal), modifier, content)
    }
  }

@Composable
fun <T> PreviewWithColorParams(
  params: ColorParams<T>,
  modifier: Modifier = Modifier,
  isPrivacyEnabled: Boolean = false,
  isModal: Boolean = false,
  content: @Composable T.() -> Unit,
) {
  WithCompositionLocals(isPrivacyEnabled = isPrivacyEnabled) {
    AktualTheme(params.colors) {
      PreviewSurface(params.colors.previewBackground(isModal), modifier) {
        with(params.data) { content() }
      }
    }
  }
}

// Like the app root, with an overlay above the content for things like the docked keypad
@Composable
@Suppress("ModifierNotUsedAtRoot", "ModifierWithoutDefault")
private fun PreviewSurface(color: Color, modifier: Modifier, content: @Composable () -> Unit) {
  val overlay = remember { RootOverlay() }
  CompositionLocalProvider(LocalRootOverlay provides overlay) {
    Box(propagateMinConstraints = true) {
      Surface(modifier = modifier, color = color, content = content)
      Box(Modifier.matchParentSize(), contentAlignment = BottomCenter) { overlay.Content() }
    }
  }
}

/** Sheet content sits on [Colors.modalBackground], so pass `isModal` to preview it on that */
private fun Colors.previewBackground(isModal: Boolean) =
  if (isModal) modalBackground else backgroundPage

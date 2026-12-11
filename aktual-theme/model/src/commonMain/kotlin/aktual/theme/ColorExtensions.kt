package aktual.theme

import androidx.compose.ui.graphics.Color

internal fun Color.withOpacity(fraction: Number): Color = copy(alpha = alpha * fraction.toFloat())

/** Mixes [fraction] of [other] into this colour in sRGB, like CSS `color-mix(in srgb, ...)`. */
internal fun Color.mixSrgb(other: Color, fraction: Float): Color =
  Color(
    red = red + (other.red - red) * fraction,
    green = green + (other.green - green) * fraction,
    blue = blue + (other.blue - blue) * fraction,
    alpha = alpha + (other.alpha - alpha) * fraction,
  )

// Upstream's colors.ts works these out from the sidebar text and background in every theme,
// custom ones included
fun deriveSidebarItemTextSubdued(text: Color, background: Color): Color =
  text.mixSrgb(background, fraction = 0.12f)

fun deriveSidebarTextSubdued(text: Color, background: Color): Color =
  text.mixSrgb(background, fraction = 0.2f)

fun deriveSidebarTextMuted(text: Color, background: Color): Color =
  text.mixSrgb(background, fraction = 0.4f)

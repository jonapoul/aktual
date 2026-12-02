package aktual.theme

import androidx.compose.ui.graphics.Color

internal fun Color.withOpacity(fraction: Number): Color = copy(alpha = alpha * fraction.toFloat())

/** Mixes [fraction] of [other] into this colour in sRGB, like CSS `color-mix(in srgb, ...)`. */
fun Color.mixSrgb(other: Color, fraction: Float): Color =
  Color(
    red = red + (other.red - red) * fraction,
    green = green + (other.green - green) * fraction,
    blue = blue + (other.blue - blue) * fraction,
    alpha = alpha + (other.alpha - alpha) * fraction,
  )

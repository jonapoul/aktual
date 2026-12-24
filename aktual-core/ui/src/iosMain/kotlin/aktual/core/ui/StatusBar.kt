package aktual.core.ui

import androidx.compose.runtime.staticCompositionLocalOf

/** Sets whether the status bar's text is dark, for light backgrounds, or light. */
fun interface StatusBar {
  fun setDarkText(isDark: Boolean)
}

val LocalStatusBar = staticCompositionLocalOf<StatusBar?> { null }

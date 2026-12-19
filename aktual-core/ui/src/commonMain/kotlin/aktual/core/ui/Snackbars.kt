package aktual.core.ui

import aktual.core.icons.AktualIcons
import aktual.core.icons.Delete
import aktual.core.l10n.Strings
import aktual.core.ui.AktualTheme.colors
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarDefaults
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarDuration.Indefinite
import androidx.compose.material3.SnackbarDuration.Short
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

// Shows snackbars from a host above the screens, so one shown just before navigating away stays up
@Stable
class Snackbars
internal constructor(
  internal val hostState: SnackbarHostState,
  private val scope: CoroutineScope,
) {
  private val keyed = mutableMapOf<Any, Job>()

  // A snackbar shown with the same [key] as one still waiting or showing replaces it
  fun show(key: Any? = null, block: suspend SnackbarHostState.() -> Unit) {
    if (key == null) {
      scope.launch { hostState.block() }
      return
    }
    keyed.remove(key)?.cancel()
    val job = scope.launch { hostState.block() }
    keyed[key] = job
    job.invokeOnCompletion { if (keyed[key] === job) keyed.remove(key) }
  }

  fun show(key: Any? = null, message: String) = show(key) { showNoticeSnackbar(message) }
}

// Shown in notice colours, like upstream's message notifications: confirmations, undo prompts and
// other neutral messages
suspend fun SnackbarHostState.showNoticeSnackbar(
  message: String,
  actionLabel: String? = null,
  withDismissAction: Boolean = false,
  duration: SnackbarDuration = if (actionLabel == null) Short else Indefinite,
): SnackbarResult =
  showSnackbar(
    SeveritySnackbarVisuals(message, Notice, actionLabel, withDismissAction, duration),
  )

// Shown in error colours, as upstream's error notifications
suspend fun SnackbarHostState.showErrorSnackbar(
  message: String,
  actionLabel: String? = null,
  withDismissAction: Boolean = false,
  duration: SnackbarDuration = if (actionLabel == null) Short else Indefinite,
): SnackbarResult =
  showSnackbar(
    SeveritySnackbarVisuals(message, Danger, actionLabel, withDismissAction, duration),
  )

// Shown in warning colours, for things that partly worked or need the user's attention
suspend fun SnackbarHostState.showWarningSnackbar(
  message: String,
  actionLabel: String? = null,
  withDismissAction: Boolean = false,
  duration: SnackbarDuration = if (actionLabel == null) Short else Indefinite,
): SnackbarResult =
  showSnackbar(
    SeveritySnackbarVisuals(message, Warning, actionLabel, withDismissAction, duration),
  )

private enum class Severity {
  Notice,
  Danger,
  Warning,
}

private class SeveritySnackbarVisuals(
  override val message: String,
  val severity: Severity,
  override val actionLabel: String?,
  override val withDismissAction: Boolean,
  override val duration: SnackbarDuration,
) : SnackbarVisuals

val LocalSnackbars = staticCompositionLocalOf<Snackbars> { error("No Snackbars provided") }

@Composable
fun rememberSnackbars(): Snackbars {
  val scope = rememberCoroutineScope()
  return remember(scope) { Snackbars(SnackbarHostState(), scope) }
}

@Composable
fun SnackbarsHost(snackbars: Snackbars, modifier: Modifier = Modifier) =
  AktualSnackbarHost(
    hostState = snackbars.hostState,
    modifier = modifier.padding(bottom = LocalBottomSpacing.current + bottomNavBarPadding()),
  )

@Composable
fun AktualSnackbarHost(hostState: SnackbarHostState, modifier: Modifier = Modifier) =
  SnackbarHost(hostState = hostState, modifier = modifier, snackbar = ::AktualSnackbar)

// Renders snackbars from showNoticeSnackbar, showErrorSnackbar and showWarningSnackbar in their
// colours, and any others like a tooltip
@Composable
private fun AktualSnackbar(data: SnackbarData, modifier: Modifier = Modifier) {
  val visuals = data.visuals
  val [border, background, content] =
    with(colors) {
      when ((visuals as? SeveritySnackbarVisuals)?.severity) {
        Notice -> Triple(success, noticeBackground, legibleOn(noticeBackground, noticeTextDark))
        Danger -> Triple(error, errorBackground, errorTextDark)
        Warning -> Triple(warning, warningBackground, warningTextDark)
        null -> Triple(tooltipBorder, tooltipBackground, tooltipText)
      }
    }
  // A fresh state per snackbar, so the next one doesn't appear already swiped away
  val dismissState = key(data) { rememberSwipeToDismissBoxState() }
  SwipeToDismissBox(
    state = dismissState,
    backgroundContent = {},
    modifier = modifier,
    onDismiss = { data.dismiss() },
  ) {
    AktualSnackbarContent(
      border = border,
      background = background,
      content = content,
      visuals = visuals,
      data = data,
    )
  }
}

@Composable
private fun AktualSnackbarContent(
  border: Color,
  background: Color,
  content: Color,
  visuals: SnackbarVisuals,
  data: SnackbarData,
) {
  // Material's Snackbar(snackbarData) pads outside the given modifier, which would leave the
  // border floating 12dp clear of the surface, so pad first and draw the border on the surface
  // itself
  Snackbar(
    modifier = Modifier.padding(Dimens.VeryLarge).border(Hairline, border, SnackbarDefaults.shape),
    containerColor = background,
    contentColor = content,
    action =
      visuals.actionLabel?.let { label ->
        {
          BasicTextButton(
            text = label,
            colors = { ButtonDefaults.textButtonColors(contentColor = content) },
            onClick = data::performAction,
          )
        }
      },
    dismissAction =
      if (visuals.withDismissAction) {
        {
          BasicIconButton(
            imageVector = AktualIcons.Delete,
            contentDescription = Strings.commonClose,
            colors =
              IconButtonColorProvider { theme, state ->
                theme.bareIconButton(state).copy(contentColor = content)
              },
            onClick = data::dismiss,
          )
        }
      } else {
        null
      },
    content = { Text(visuals.message) },
  )
}

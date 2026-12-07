package aktual.core.ui

import aktual.core.icons.AktualIcons
import aktual.core.icons.CheveronLeft
import aktual.core.icons.Delete
import aktual.core.l10n.Strings
import aktual.core.ui.AktualTheme.colors
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetState
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag

/**
 * A wrapper around [ModalBottomSheet] that signals [DialogBlurState] so the background blur overlay
 * animates in while this sheet is showing. Pass [blurBackground] as false to keep the content
 * behind the sheet readable. A back button shows beside the drag handle while [onBack] is set.
 * While [isDismissible] is false, swiping, tapping outside, back and the close button don't hide
 * it, so it only closes from its own buttons.
 */
@Composable
fun AktualModalBottomSheet(
  onDismissRequest: () -> Unit,
  modifier: Modifier = Modifier,
  sheetState: SheetState = rememberBottomSheetState(initialValue = Hidden),
  blurBackground: Boolean = true,
  onBack: (() -> Unit)? = null,
  isDismissible: Boolean = true,
  content: @Composable ColumnScope.() -> Unit,
) {
  // The sheet only starts animating in once the dialog window has measured it, so follow its
  // target value rather than composition to keep the blur in step, like the scrim does
  val dialogBlurState = LocalDialogBlurState.current
  val isSheetShowing by remember(sheetState) { derivedStateOf { sheetState.targetValue != Hidden } }
  val blur = blurBackground && isSheetShowing
  DisposableEffect(blur) {
    if (blur) dialogBlurState.activeDialogCount++
    onDispose { if (blur) dialogBlurState.activeDialogCount-- }
  }

  val density = LocalDensity.current
  val ime = WindowInsets.ime
  LaunchedEffect(sheetState) {
    snapshotFlow { ime.getBottom(density) > 0 }
      .collect { isVisible ->
        if (isVisible) {
          sheetState.expand()
        }
      }
  }

  ModalBottomSheet(
    modifier = modifier,
    onDismissRequest = onDismissRequest,
    sheetState = sheetState,
    sheetGesturesEnabled = isDismissible,
    properties =
      ModalBottomSheetProperties(
        shouldDismissOnBackPress = isDismissible,
        shouldDismissOnClickOutside = isDismissible,
      ),
    containerColor = colors.modalBackground,
    contentColor = colors.text,
    dragHandle = {
      Box(modifier = Modifier.fillMaxWidth()) {
        if (onBack != null) {
          AktualIconButton(
            modifier = Modifier.align(CenterStart).testTag(Tags.SheetBack),
            imageVector = AktualIcons.CheveronLeft,
            contentDescription = Strings.navBack,
            onClick = onBack,
          )
        }
        BottomSheetDefaults.DragHandle(modifier = Modifier.align(Center))
        if (isDismissible) {
          AktualIconButton(
            modifier = Modifier.align(CenterEnd),
            imageVector = AktualIcons.Delete,
            contentDescription = Strings.commonClose,
            onClick = onDismissRequest,
          )
        }
      }
    },
    content = {
      ProvideSurfaceColor(colors.modalBackground) {
        CompositionLocalProvider(LocalSheetState provides sheetState) {
          Column(modifier = Modifier.fillMaxWidth().animateContentSize()) { content() }
        }
      }
    },
  )
}

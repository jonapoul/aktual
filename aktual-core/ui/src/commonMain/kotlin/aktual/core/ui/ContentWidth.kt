package aktual.core.ui

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment.Companion.CenterHorizontally
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp

// Widest a form or settings page gets on a wide window
val FormMaxWidth = 640.dp

// Widest a list of plain rows gets on a wide window
val ListMaxWidth = 840.dp

/**
 * Centres the content in a column at most [maxWidth] wide. Put it after the scroll modifier, so the
 * scroll area and scrollbar still span the whole width.
 */
fun Modifier.limitContentWidth(maxWidth: Dp = FormMaxWidth): Modifier =
  wrapContentWidth(CenterHorizontally).widthIn(max = maxWidth).fillMaxWidth()

/**
 * Passes [content] the horizontal padding that centres a lazy list's items in a column at most
 * [maxWidth] wide, added to [contentPadding]. Unlike [limitContentWidth] on the list, the list
 * still scrolls from anywhere across the window.
 */
@Composable
fun LimitedWidthBox(
  modifier: Modifier = Modifier,
  contentPadding: PaddingValues = PaddingValues(),
  maxWidth: Dp = ListMaxWidth,
  content: @Composable BoxScope.(PaddingValues) -> Unit,
) {
  BoxWithConstraints(modifier) {
    val margin = ((this.maxWidth - maxWidth) / 2).coerceAtLeast(0.dp)
    content(HorizontalMarginPadding(contentPadding, margin))
  }
}

@Immutable
private data class HorizontalMarginPadding(val base: PaddingValues, val margin: Dp) :
  PaddingValues {
  override fun calculateLeftPadding(layoutDirection: LayoutDirection): Dp =
    base.calculateLeftPadding(layoutDirection) + margin

  override fun calculateTopPadding(): Dp = base.calculateTopPadding()

  override fun calculateRightPadding(layoutDirection: LayoutDirection): Dp =
    base.calculateRightPadding(layoutDirection) + margin

  override fun calculateBottomPadding(): Dp = base.calculateBottomPadding()
}

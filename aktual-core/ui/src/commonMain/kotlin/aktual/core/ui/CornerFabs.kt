package aktual.core.ui

import aktual.core.icons.Add
import aktual.core.icons.AktualIcons
import aktual.core.icons.Delete
import aktual.core.icons.SearchAlternate
import aktual.core.l10n.Strings
import aktual.core.ui.AktualTheme.typography
import aktual.theme.Colors
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment.Companion.BottomCenter
import androidx.compose.ui.Alignment.Companion.BottomEnd
import androidx.compose.ui.Alignment.Companion.BottomStart
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color.Companion.Transparent
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay

// Room at the end of scrolling content so the last item can scroll out from under a FAB
val FabClearance = 72.dp

/**
 * Places FABs in the bottom corners of the screen, above the nav bar. Usually an icon-only
 * [SearchFab] at the start and the screen's main [AktualFab] (e.g. create) at the end, with a
 * one-word label. End the scrolling content with [FabClearance].
 */
@Composable
fun BoxScope.CornerFabs(
  modifier: Modifier = Modifier,
  start: @Composable BoxScope.() -> Unit = {},
  end: @Composable BoxScope.() -> Unit = {},
) {
  val density = LocalDensity.current
  val windowHeight = LocalWindowInfo.current.containerSize.height
  var aboveWindowBottom by remember { mutableIntStateOf(0) }
  val spacing = with(density) { LocalBottomSpacing.current.roundToPx() }
  val navBar = WindowInsets.navigationBars.getBottom(density)
  val ime = WindowInsets.ime.getBottom(density)

  // The keyboard covers the nav bar and bottom spacing. Skip however far a parent (e.g. with
  // imePadding()) already lifted us off the bottom of the window
  val clearance = (maxOf(navBar + spacing, ime) - aboveWindowBottom).coerceAtLeast(0)

  Box(
    modifier =
      modifier
        .align(BottomCenter)
        .fillMaxWidth()
        .onPlaced { coords ->
          val bottom = coords.positionInWindow().y.roundToInt() + coords.size.height
          aboveWindowBottom = (windowHeight - bottom).coerceAtLeast(0)
        }
        .padding(
          start = Dimens.Huge,
          end = Dimens.Huge,
          bottom = Dimens.Huge + with(density) { clearance.toDp() },
        ),
  ) {
    Box(modifier = Modifier.align(BottomStart), content = start)
    Box(modifier = Modifier.align(BottomEnd), content = end)
  }
}

/**
 * [CornerFabs] with a search FAB at the start that expands across the screen into a search field
 * while [isSearching], hiding the [end] FAB. Back closes the search.
 */
@Composable
fun BoxScope.SearchCornerFabs(
  isSearching: Boolean,
  query: String,
  contentDescription: String,
  placeholder: String,
  onOpenSearch: () -> Unit,
  onCloseSearch: () -> Unit,
  onQueryChange: (String) -> Unit,
  modifier: Modifier = Modifier,
  isSearchVisible: Boolean = true,
  isFaded: Boolean = false,
  end: @Composable BoxScope.() -> Unit = {},
) {
  BackHandler(enabled = isSearching, onBack = onCloseSearch)

  CornerFabs(
    modifier = modifier,
    start = {
      ExpandingSearchFab(
        isSearching = isSearching,
        query = query,
        contentDescription = contentDescription,
        placeholder = placeholder,
        onOpen = onOpenSearch,
        onClose = onCloseSearch,
        onQueryChange = onQueryChange,
        isVisible = isSearchVisible || isSearching,
        isFaded = isFaded && !isSearching,
      )
    },
    end = {
      AnimatedVisibility(
        visible = !isSearching,
        enter = scaleIn(initialScale = FAB_HIDDEN_SCALE) + fadeIn(),
        exit = scaleOut(targetScale = FAB_HIDDEN_SCALE) + fadeOut(),
      ) {
        Box(content = end)
      }
    },
  )
}

@Composable
private fun ExpandingSearchFab(
  isSearching: Boolean,
  query: String,
  contentDescription: String,
  placeholder: String,
  onOpen: () -> Unit,
  onClose: () -> Unit,
  onQueryChange: (String) -> Unit,
  isVisible: Boolean,
  isFaded: Boolean,
  modifier: Modifier = Modifier,
) {
  val themeColors = AktualTheme.colors
  val buttonColors = themeColors.fabColors(Tonal, isPressed = false)
  val border = themeColors.buttonBorder(Tonal, isEnabled = true)
  val alpha by animateFloatAsState(if (isFaded) FAB_FADED_ALPHA else 1f)
  val focusManager = LocalFocusManager.current

  AnimatedVisibility(
    modifier = modifier,
    visible = isVisible,
    enter = slideInVertically { it } + scaleIn(initialScale = FAB_HIDDEN_SCALE) + fadeIn(),
    exit = slideOutVertically { it } + scaleOut(targetScale = FAB_HIDDEN_SCALE) + fadeOut(),
  ) {
    // Size animates before fillMaxWidth applies, so the background grows with it
    Row(
      modifier =
        Modifier.alpha(alpha)
          .clip(RounderCardShape)
          .background(buttonColors.containerColor)
          .then(if (border != null) Modifier.border(border, RounderCardShape) else Modifier)
          .clickable(enabled = !isSearching, onClick = onOpen)
          .animateContentSize()
          .then(if (isSearching) Modifier.fillMaxWidth() else Modifier)
          .height(FabSize)
          .padding(start = FabSidePadding, end = if (isSearching) Dimens.Small else FabSidePadding),
      verticalAlignment = CenterVertically,
    ) {
      Icon(
        modifier = Modifier.size(FabIconSize),
        imageVector = AktualIcons.SearchAlternate,
        contentDescription = contentDescription.takeUnless { isSearching },
        tint = buttonColors.contentColor,
      )

      if (isSearching) {
        ProvideTextStyle(value = typography.bodyLarge) {
          SearchField(
            modifier = Modifier.weight(1f),
            initialQuery = query,
            placeholder = placeholder,
            onQueryChange = onQueryChange,
            focusOnOpen = query.isEmpty(),
            clearable = false,
            colors = themeColors.textField(focusedContainer = Transparent),
          )
        }

        AktualIconButton(
          imageVector = AktualIcons.Delete,
          contentDescription = Strings.commonCloseSearch,
          onClick = {
            focusManager.clearFocus()
            onClose()
          },
        )
      }
    }
  }
}

private val FabSize = 56.dp
private val FabSidePadding = 16.dp

// Icon only, so it never crowds the end FAB. Still fades with it while scrolling down
@Composable
fun SearchFab(
  contentDescription: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  isVisible: Boolean = true,
  isFaded: Boolean = false,
) {
  AktualFab(
    modifier = modifier,
    text = contentDescription,
    icon = AktualIcons.SearchAlternate,
    kind = Tonal,
    isVisible = isVisible,
    isExpanded = false,
    isFaded = isFaded,
    onClick = onClick,
  )
}

private const val PREVIEW_SEARCH = "Search"

@Preview
@Composable
private fun PreviewSearchCornerFabs(
  @PreviewParameter(BooleanColorParameters::class) params: ColorParams<Boolean>,
) =
  PreviewWithColorParams(params) {
    Box(modifier = Modifier.width(360.dp).height(120.dp)) {
      SearchCornerFabs(
        isSearching = this@PreviewWithColorParams,
        query = "",
        contentDescription = PREVIEW_SEARCH,
        placeholder = PREVIEW_SEARCH,
        onOpenSearch = {},
        onCloseSearch = {},
        onQueryChange = {},
        end = { AktualFab(text = "Create", icon = AktualIcons.Add, onClick = {}) },
      )
    }
  }

@Preview
@NoScreenshot
@Composable
private fun PreviewSearchCornerFabsAnimating(
  @PreviewParameter(ColorParameters::class) colors: Colors,
) =
  PreviewWithColors(colors) {
    var isSearching by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
      while (true) {
        delay(1.seconds)
        isSearching = !isSearching
      }
    }
    Box(modifier = Modifier.width(360.dp).height(120.dp)) {
      SearchCornerFabs(
        isSearching = isSearching,
        query = "Open in interactive mode",
        contentDescription = PREVIEW_SEARCH,
        placeholder = PREVIEW_SEARCH,
        onOpenSearch = {},
        onCloseSearch = {},
        onQueryChange = {},
        end = { AktualFab(text = "Create", icon = AktualIcons.Add, onClick = {}) },
      )
    }
  }

package aktual.core.ui

import aktual.core.icons.AktualIcons
import aktual.core.icons.SearchAlternate
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.Dimens.Large
import aktual.theme.Colors
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Icon
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment.Companion.CenterHorizontally
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.filter

private val QueryDebounce = 300.milliseconds

/**
 * Full screen search layout, with a back button and search field in the top bar. Scrolling
 * [listState] hides the keyboard. [focusOnOpen] focuses the field and shows the keyboard on first
 * open.
 */
@Composable
fun SearchScaffold(
  initialQuery: String,
  placeholder: String,
  listState: LazyListState,
  onQueryChange: (String) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
  focusOnOpen: Boolean = true,
  content: @Composable (PaddingValues) -> Unit,
) {
  HideKeyboardOnScroll(listState)

  Scaffold(
    modifier = modifier.fillMaxSize().imePadding(),
    topBar = {
      TopAppBar(
        colors = colors.transparentTopAppBarColors(),
        navigationIcon = { NavBackIconButton(onClick = onBack) },
        title = {
          SearchField(initialQuery, placeholder, onQueryChange, focusOnOpen = focusOnOpen)
        },
      )
    },
  ) { innerPadding ->
    Box(modifier = Modifier.fillMaxSize()) {
      PageBackground()
      content(innerPadding)
    }
  }
}

@Composable
fun HideKeyboardOnScroll(listState: LazyListState) {
  val keyboard = LocalSoftwareKeyboardController.current
  val focusManager = LocalFocusManager.current

  LaunchedEffect(listState) {
    snapshotFlow { listState.isScrollInProgress }
      .filter { it }
      .collect {
        keyboard?.hide()
        focusManager.clearFocus()
      }
  }
}

/** Debounced search text field, for a top bar title. */
@OptIn(FlowPreview::class)
@Composable
fun SearchField(
  initialQuery: String,
  placeholder: String,
  onQueryChange: (String) -> Unit,
  modifier: Modifier = Modifier,
  focusOnOpen: Boolean = true,
  clearable: Boolean = true,
  colors: TextFieldColors = AktualTheme.colors.textField(),
) {
  val state = rememberTextFieldState(initialText = initialQuery)
  val focusRequester = remember { FocusRequester() }
  val keyboard = LocalSoftwareKeyboardController.current
  val focusManager = LocalFocusManager.current
  val currentOnQueryChange by rememberUpdatedState(onQueryChange)
  var hasFocused by rememberSaveable { mutableStateOf(!focusOnOpen) }

  // Only on first open, not when coming back from another screen
  LaunchedEffect(Unit) {
    if (!hasFocused) {
      focusRequester.requestFocus()
      hasFocused = true
    }
  }

  LaunchedEffect(state) {
    snapshotFlow { state.text.toString() }
      .debounce { query -> if (query.isEmpty()) Duration.ZERO else QueryDebounce }
      .collect { query -> currentOnQueryChange(query) }
  }

  ProvideTextStyle(value = typography.bodyLarge) {
    AktualTextField(
      modifier = modifier.focusRequester(focusRequester).fillMaxWidth(),
      state = state,
      singleLine = true,
      placeholderText = placeholder,
      showBorder = false,
      clearable = clearable,
      colors = colors,
      keyboardOptions = KeyboardOptions(imeAction = Search),
      onKeyboardAction = {
        keyboard?.hide()
        focusManager.clearFocus()
      },
    )
  }
}

/**
 * Scrolls [listState] back to the top when [query] changes to a new non-null value, but not when
 * coming back to the screen with the same query.
 */
@Composable
fun ScrollToTopOnNewQuery(listState: LazyListState, query: String?) {
  var lastQuery by rememberSaveable { mutableStateOf(query) }
  SideEffect(query) {
    if (query != null && query != lastQuery) {
      lastQuery = query
      listState.requestScrollToItem(0)
    }
  }
}

@Composable
fun SearchMessage(
  text: String,
  modifier: Modifier = Modifier,
  icon: ImageVector = AktualIcons.SearchAlternate,
) =
  Box(modifier = modifier.fillMaxSize().padding(32.dp), contentAlignment = Center) {
    Column(
      horizontalAlignment = CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(Large),
    ) {
      Icon(
        modifier = Modifier.size(48.dp),
        imageVector = icon,
        contentDescription = null,
        tint = colors.textTertiary,
      )
      Text(
        text = text,
        color = colors.textTertiary,
        style = typography.bodyLarge,
        textAlign = Center,
      )
    }
  }

fun Modifier.searchResultCard(
  colors: Colors,
  onClick: () -> Unit,
  padding: PaddingValues = PaddingValues(12.dp),
  enabled: Boolean = true,
): Modifier =
  fillMaxWidth()
    .clip(CardShape)
    .background(colors.background)
    .clickable(enabled = enabled, onClick = onClick)
    .padding(padding)

// Bolds each case-insensitive match of query in text
@Composable
fun rememberHighlighted(text: String, query: String): AnnotatedString =
  remember(text, query) { AnnotatedString(text).highlighted(query) }

// Bolds each case-insensitive match of query, keeping any existing styles
fun AnnotatedString.highlighted(query: String): AnnotatedString {
  if (query.isEmpty()) return this
  val source = this
  return buildAnnotatedString {
    append(source)
    var index = source.text.indexOf(query, ignoreCase = true)
    while (index >= 0) {
      addStyle(SpanStyle(fontWeight = Bold), index, index + query.length)
      index = source.text.indexOf(query, startIndex = index + query.length, ignoreCase = true)
    }
  }
}

@Preview
@Composable
private fun PreviewSearchMessage(@PreviewParameter(ColorParameters::class) colors: Colors) =
  PreviewWithColors(colors) { SearchMessage(text = "Enter some text to search") }

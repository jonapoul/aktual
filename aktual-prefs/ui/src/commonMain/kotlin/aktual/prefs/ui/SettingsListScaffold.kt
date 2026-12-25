package aktual.prefs.ui

import aktual.core.nav.SettingsHighlight
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.AktualTopAppBar
import aktual.core.ui.BottomSpacing
import aktual.core.ui.Dimens
import aktual.core.ui.FormMaxWidth
import aktual.core.ui.LimitedWidthBox
import aktual.core.ui.NavBackIconButton
import aktual.core.ui.PageBackground
import aktual.core.ui.hazedTopBar
import aktual.core.ui.hazedTopBarContent
import aktual.core.ui.hazedTopBarContentPadding
import aktual.core.ui.rememberHazedTopBarState
import aktual.core.ui.scrollbar
import aktual.prefs.components.LocalPreferenceHighlighter
import aktual.prefs.components.ScrollToHighlight
import aktual.prefs.components.rememberPreferenceHighlighter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier

@Composable
internal fun SettingsListScaffold(
  title: String,
  description: String?,
  onBack: () -> Unit,
  actions: @Composable RowScope.() -> Unit = {},
  highlight: SettingsHighlight? = null,
  content: LazyListScope.() -> Unit,
) {
  val listState = rememberLazyListState()
  val hazeState = rememberHazedTopBarState()

  ProvidePreferenceHighlight(highlight, listState) {
    Scaffold(
      topBar = {
        AktualTopAppBar(
          modifier = Modifier.hazedTopBar(hazeState, listState),
          scrollBehavior = hazeState.scrollBehavior,
          navigationIcon = { NavBackIconButton(onClick = onBack) },
          title = { Text(title) },
          actions = actions,
        )
      },
    ) { innerPadding ->
      Box {
        PageBackground()
        val contentPadding = hazedTopBarContentPadding(hazeState, innerPadding)
        LimitedWidthBox(
          modifier = Modifier.hazedTopBarContent(hazeState, innerPadding).fillMaxSize(),
          contentPadding = contentPadding,
          maxWidth = FormMaxWidth,
        ) { padding ->
          SettingsList(
            listState = listState,
            description = description,
            modifier =
              Modifier.fillMaxSize().scrollbar(listState, contentPadding).padding(Dimens.Large),
            contentPadding = padding,
            content = content,
          )
        }
      }
    }
  }
}

@Composable
internal fun SettingsList(
  listState: LazyListState,
  description: String?,
  modifier: Modifier = Modifier,
  contentPadding: PaddingValues = PaddingValues(),
  content: LazyListScope.() -> Unit,
) {
  LazyColumn(
    modifier = modifier,
    state = listState,
    contentPadding = contentPadding,
    verticalArrangement = Arrangement.spacedBy(Dimens.VeryLarge),
  ) {
    if (description != null) {
      item {
        Text(
          modifier = Modifier.padding(horizontal = Dimens.VeryLarge),
          text = description,
          style = typography.bodyMedium,
          color = colors.textSecondary,
        )
      }
    }
    content()
    item { BottomSpacing() }
  }
}

// Scrolls to and flashes the setting matching highlight, once
@Composable
internal fun ProvidePreferenceHighlight(
  highlight: SettingsHighlight?,
  listState: LazyListState,
  content: @Composable () -> Unit,
) {
  val highlighter = rememberPreferenceHighlighter(highlight?.group, highlight?.title)
  if (highlighter != null) ScrollToHighlight(highlighter, listState)
  CompositionLocalProvider(LocalPreferenceHighlighter provides highlighter, content = content)
}

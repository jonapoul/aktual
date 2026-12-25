package aktual.core.ui

import aktual.core.ui.AktualTheme.colors
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Transparent top bar, which shrinks when the window is short, like a phone in landscape. Pass
 * [HazedTopBarState.scrollBehavior] to also hide it there while scrolling down.
 */
@Composable
fun AktualTopAppBar(
  title: @Composable () -> Unit,
  modifier: Modifier = Modifier,
  scrollBehavior: CollapsingTopBarBehavior? = null,
  navigationIcon: @Composable () -> Unit = {},
  actions: @Composable RowScope.() -> Unit = {},
) =
  TopAppBar(
    title = title,
    modifier = modifier,
    navigationIcon = navigationIcon,
    actions = actions,
    expandedHeight = topAppBarHeight(),
    colors = colors.transparentTopAppBarColors(),
    scrollBehavior = scrollBehavior,
  )

@Composable
fun topAppBarHeight(): Dp =
  if (isCompactHeight()) CompactHeight else TopAppBarDefaults.TopAppBarExpandedHeight

// Just enough for an icon button's touch target
private val CompactHeight = 48.dp

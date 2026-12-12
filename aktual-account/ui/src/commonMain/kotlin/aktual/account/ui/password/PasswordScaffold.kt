package aktual.account.ui.password

import aktual.account.ui.login.MaxContentWidth
import aktual.core.icons.AktualIcons
import aktual.core.icons.Cloud
import aktual.core.model.AktualVersions
import aktual.core.model.ServerUrl
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.BottomSpacing
import aktual.core.ui.CardRow
import aktual.core.ui.NavBackIconButton
import aktual.core.ui.VersionsText
import aktual.core.ui.VerticalSpacer
import aktual.core.ui.WavyBackground
import aktual.core.ui.hazedTopBar
import aktual.core.ui.hazedTopBarContent
import aktual.core.ui.hazedTopBarContentPadding
import aktual.core.ui.rememberHazedTopBarState
import aktual.core.ui.transparentTopAppBarColors
import aktual.core.ui.verticalScrollWithBar
import androidx.compose.animation.CapturedAnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.recalculateWindowInsets
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Alignment.Companion.CenterHorizontally
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

// The layout around a password form: a blurred top bar, and a scrolling column that stays clear of
// the keyboard
@Composable
internal fun PasswordScaffold(
  versions: AktualVersions,
  onBack: () -> Unit,
  content: @Composable () -> Unit,
) {
  val hazeState = rememberHazedTopBarState()
  val scrollState = rememberScrollState()

  Scaffold(
    topBar = {
      TopAppBar(
        modifier = Modifier.hazedTopBar(hazeState, scrollState),
        colors = colors.transparentTopAppBarColors(),
        navigationIcon = { NavBackIconButton { onBack() } },
        title = { /* empty */ },
      )
    },
  ) { innerPadding ->
    Box {
      WavyBackground()

      Column(modifier = Modifier.hazedTopBarContent(hazeState, innerPadding).fillMaxSize()) {
        val contentPadding = hazedTopBarContentPadding(hazeState, innerPadding)
        Column(
          modifier =
            Modifier.weight(1f)
              .fillMaxWidth()
              // Only pad for the part of the keyboard that's taller than the versions text below
              .recalculateWindowInsets()
              .imePadding()
              .verticalScrollWithBar(scrollState, contentPadding, behindBottomBars = false)
              .wrapContentWidth(CenterHorizontally)
              .widthIn(max = MaxContentWidth)
              .padding(contentPadding)
              .padding(horizontal = 16.dp, vertical = 4.dp),
          content = { content() },
        )

        VerticalSpacer(20.dp)

        VersionsText(
          modifier = Modifier.align(Alignment.End).padding(horizontal = 16.dp),
          versions = versions,
        )

        BottomSpacing()
      }
    }
  }
}

@Composable
internal fun ServerRow(serverUrl: ServerUrl, modifier: Modifier = Modifier) =
  CardRow(
    modifier = modifier,
    contentPadding = PaddingValues(12.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = CenterVertically,
  ) {
    Icon(
      modifier = Modifier.size(24.dp),
      imageVector = AktualIcons.Cloud,
      contentDescription = null,
      tint = colors.pageTextLight,
    )

    Text(
      text = serverUrl.baseUrl,
      style = typography.bodyMedium,
      fontWeight = SemiBold,
      maxLines = 1,
      overflow = Ellipsis,
    )
  }

@Composable
internal fun AnimatedBanner(visible: Boolean, content: @Composable () -> Unit) =
  CapturedAnimatedVisibility(
    visible = visible,
    enter = fadeIn() + expandVertically(expandFrom = Alignment.Top),
    exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Top),
    content = { content() },
  )

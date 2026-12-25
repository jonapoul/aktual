package aktual.account.ui.password

import aktual.account.ui.login.MaxContentWidth
import aktual.core.icons.AktualIcons
import aktual.core.icons.Cloud
import aktual.core.model.AktualVersions
import aktual.core.model.ServerUrl
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.AktualTopAppBar
import aktual.core.ui.BottomSpacing
import aktual.core.ui.CardRow
import aktual.core.ui.Dimens
import aktual.core.ui.NavBackIconButton
import aktual.core.ui.VersionsText
import aktual.core.ui.VerticalSpacer
import aktual.core.ui.WavyBackground
import aktual.core.ui.hazedTopBar
import aktual.core.ui.hazedTopBarContent
import aktual.core.ui.hazedTopBarContentPadding
import aktual.core.ui.overlappingImePadding
import aktual.core.ui.padding
import aktual.core.ui.rememberHazedTopBarState
import aktual.core.ui.verticalScrollWithBar
import androidx.compose.animation.CapturedAnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Alignment.Companion.CenterHorizontally
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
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
      AktualTopAppBar(
        modifier = Modifier.hazedTopBar(hazeState, scrollState),
        scrollBehavior = hazeState.scrollBehavior,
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
              .overlappingImePadding()
              .verticalScrollWithBar(scrollState, contentPadding, behindBottomBars = false)
              .wrapContentWidth(CenterHorizontally)
              .widthIn(max = MaxContentWidth)
              .padding(contentPadding)
              .padding(horizontal = Dimens.Huge, vertical = Dimens.Medium),
          content = { content() },
        )

        VerticalSpacer(Dimens.Huge)

        VersionsText(
          modifier = Modifier.align(Alignment.End).padding(horizontal = Dimens.Huge),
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
    contentPadding = Dimens.VeryLarge.padding,
    horizontalArrangement = Arrangement.spacedBy(Dimens.VeryLarge),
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

// A banner with a gap above it, so the gap goes away with the banner
@Composable
internal fun SpacedBanner(gap: Dp = Dimens.Huge, content: @Composable () -> Unit) = Column {
  VerticalSpacer(gap)
  content()
}

@Composable
internal fun AnimatedBanner(visible: Boolean, content: @Composable () -> Unit) =
  CapturedAnimatedVisibility(
    visible = visible,
    enter = fadeIn() + expandVertically(expandFrom = Alignment.Top),
    exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Top),
    content = content,
  )

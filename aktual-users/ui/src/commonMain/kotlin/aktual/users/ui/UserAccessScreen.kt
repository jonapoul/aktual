package aktual.users.ui

import aktual.core.icons.Add
import aktual.core.icons.AktualIcons
import aktual.core.icons.CloudUpload
import aktual.core.icons.CloudWarning
import aktual.core.icons.DotsHorizontalTriple
import aktual.core.icons.LockClosed
import aktual.core.icons.Refresh
import aktual.core.icons.Servers
import aktual.core.icons.Trash
import aktual.core.l10n.Strings
import aktual.core.model.UserId
import aktual.core.nav.BackNavigator
import aktual.core.ui.AktualDropdownMenu
import aktual.core.ui.AktualDropdownMenuItem
import aktual.core.ui.AktualFab
import aktual.core.ui.AktualIconButton
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTopAppBar
import aktual.core.ui.BottomSpacing
import aktual.core.ui.CardRow
import aktual.core.ui.ChipDefaults
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.CornerFabs
import aktual.core.ui.Dimens
import aktual.core.ui.FabClearance
import aktual.core.ui.FailureAction
import aktual.core.ui.FailureScreen
import aktual.core.ui.LimitedWidthBox
import aktual.core.ui.NavBackIconButton
import aktual.core.ui.NoticeBanner
import aktual.core.ui.OnAction
import aktual.core.ui.PageBackground
import aktual.core.ui.PortraitPreview
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.RowAction
import aktual.core.ui.RowActionsBox
import aktual.core.ui.RowMenuButtonSpacer
import aktual.core.ui.ShimmerBlock
import aktual.core.ui.ShimmerLine
import aktual.core.ui.VerticalSpacer
import aktual.core.ui.contrastingTextColor
import aktual.core.ui.hazedTopBar
import aktual.core.ui.hazedTopBarContent
import aktual.core.ui.hazedTopBarContentPadding
import aktual.core.ui.isScrollingUp
import aktual.core.ui.rememberHazedTopBarState
import aktual.core.ui.scrollbar
import aktual.users.vm.AccessFailure
import aktual.users.vm.AccessItem
import aktual.users.vm.AccessLoaded
import aktual.users.vm.AccessLoading
import aktual.users.vm.AccessNotSynced
import aktual.users.vm.AccessUnsupported
import aktual.users.vm.UserAccessState
import aktual.users.vm.UserAccessViewModel
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextOverflow.Companion.Ellipsis
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.valentinilk.shimmer.Shimmer
import com.valentinilk.shimmer.ShimmerBounds.Window
import com.valentinilk.shimmer.rememberShimmer
import com.valentinilk.shimmer.shimmer
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.collections.immutable.persistentListOf

@Composable
internal fun UserAccessScreen(
  back: BackNavigator,
  closeBudget: () -> Unit,
  modifier: Modifier = Modifier,
  viewModel: UserAccessViewModel = metroViewModel(),
) {
  val state by viewModel.state.collectAsStateWithLifecycle()
  val sheet by viewModel.sheet.collectAsStateWithLifecycle()
  val uriHandler = LocalUriHandler.current

  val currentCloseBudget by rememberUpdatedState(closeBudget)
  LaunchedEffect(viewModel) { viewModel.lostAccess.collect { currentCloseBudget() } }

  UserAccessScaffold(
    modifier = modifier,
    state = state,
    onAction = { action ->
      when (action) {
        AccessNavBack -> back()
        AccessRetry -> viewModel.reload()
        AccessLearnMore -> uriHandler.openUri(ACCESS_DOCS_URL)
        Grant -> viewModel.grant()
        Transfer -> viewModel.transfer()
        is Revoke -> viewModel.revoke(action.user)
      }
    },
  )

  UserAccessSheets(
    sheet = sheet,
    onGrant = viewModel::confirmGrant,
    onConfirmRevoke = viewModel::confirmRevoke,
    onSelectOwner = viewModel::selectOwner,
    onConfirmTransfer = viewModel::confirmTransfer,
    onDismiss = viewModel::dismissSheet,
  )
}

@Composable
private fun UserAccessScaffold(
  state: UserAccessState,
  onAction: OnAction<UserAccessAction>,
  modifier: Modifier = Modifier,
) {
  val hazeState = rememberHazedTopBarState()
  val listState = rememberLazyListState()

  Scaffold(
    modifier = modifier.fillMaxSize(),
    topBar = {
      AktualTopAppBar(
        modifier = Modifier.hazedTopBar(hazeState, listState),
        scrollBehavior = hazeState.scrollBehavior,
        navigationIcon = { NavBackIconButton(onClick = { onAction(AccessNavBack) }) },
        title = { Text(text = Strings.userAccessTitle) },
        actions = {
          if (state is AccessLoaded) MoreMenu(onAction)
        },
      )
    },
  ) { innerPadding ->
    Box(modifier = Modifier.fillMaxSize()) {
      PageBackground()

      UserAccessContent(
        modifier = Modifier.hazedTopBarContent(hazeState, innerPadding),
        state = state,
        listState = listState,
        contentPadding = hazedTopBarContentPadding(hazeState, innerPadding),
        onAction = onAction,
      )

      CornerFabs(
        end = {
          AktualFab(
            text = Strings.userAccessFabAdd,
            icon = AktualIcons.Add,
            isVisible = state is AccessLoaded,
            isExpanded = listState.isScrollingUp(),
            onClick = { onAction(Grant) },
          )
        },
      )
    }
  }
}

@Composable
private fun MoreMenu(onAction: OnAction<UserAccessAction>) {
  var showMenu by remember { mutableStateOf(false) }

  Box {
    AktualIconButton(
      imageVector = AktualIcons.DotsHorizontalTriple,
      contentDescription = Strings.commonMoreOptions,
      onClick = { showMenu = true },
    )

    AktualDropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
      AktualDropdownMenuItem(
        text = Strings.userAccessTransfer,
        leadingIcon = AktualIcons.LockClosed,
        onClick = {
          showMenu = false
          onAction(Transfer)
        },
      )
    }
  }
}

@Composable
private fun UserAccessContent(
  state: UserAccessState,
  listState: LazyListState,
  contentPadding: PaddingValues,
  onAction: OnAction<UserAccessAction>,
  modifier: Modifier = Modifier,
) {
  when (state) {
    AccessUnsupported -> {
      FailureScreen(
        modifier = modifier.padding(contentPadding),
        title = Strings.userAccessUnsupported,
        reason = Strings.userAccessUnsupportedMessage,
        icon = AktualIcons.Servers,
        tone = Neutral,
        action = null,
      )
    }

    AccessNotSynced -> {
      FailureScreen(
        modifier = modifier.padding(contentPadding),
        title = Strings.userAccessNotSynced,
        reason = Strings.userAccessNotSyncedMessage,
        icon = AktualIcons.CloudUpload,
        tone = Neutral,
        action = null,
      )
    }

    is AccessFailure -> {
      FailureScreen(
        modifier = modifier.padding(contentPadding),
        title = Strings.userAccessFailure,
        icon = AktualIcons.CloudWarning,
        reason = state.cause ?: Strings.commonPleaseTryAgain,
        action =
          FailureAction(
            text = { Strings.commonRetry },
            icon = AktualIcons.Refresh,
            onClick = { onAction(AccessRetry) },
          ),
      )
    }

    AccessLoading,
    is AccessLoaded -> {
      // Only one row may be swiped open at a time
      var openId by remember { mutableStateOf<UserId?>(null) }
      val shimmer = rememberShimmer(Window)

      LimitedWidthBox(modifier = modifier.fillMaxSize(), contentPadding = contentPadding) { padding
        ->
        LazyColumn(
          modifier =
            Modifier.fillMaxSize()
              .padding(horizontal = Dimens.ScreenPadding)
              .scrollbar(listState, contentPadding),
          state = listState,
          contentPadding = padding,
          verticalArrangement = Arrangement.spacedBy(Dimens.ListItemSpacing),
        ) {
          item(key = "banner") {
            NoticeBanner(
              modifier = Modifier.padding(top = Dimens.ScreenPadding),
              text = Strings.userAccessMessage,
              onClick = { onAction(AccessLearnMore) },
            )
          }

          if (state is AccessLoaded) {
            items(state.users, key = { it.id.value }) { user ->
              SwipeableAccessRow(
                modifier = Modifier.animateItem(),
                user = user,
                isOpen = openId == user.id,
                onOpenChange = { open ->
                  openId =
                    when {
                      open -> user.id
                      openId == user.id -> null
                      else -> openId
                    }
                },
                onAction = onAction,
              )
            }
          } else {
            items(count = 2) { ShimmerAccessRow(shimmer) }
          }

          item(key = "footer") {
            Column {
              VerticalSpacer(FabClearance)
              BottomSpacing()
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SwipeableAccessRow(
  user: AccessItem,
  isOpen: Boolean,
  onOpenChange: (Boolean) -> Unit,
  onAction: OnAction<UserAccessAction>,
  modifier: Modifier = Modifier,
) {
  // The owner's access comes from owning it, so there's nothing to revoke
  if (user.isOwner) {
    AccessRow(modifier = modifier, user = user, trailing = { RowMenuButtonSpacer() })
    return
  }

  val revokeBackground = colors.errorText
  RowActionsBox(
    name = user.displayName ?: user.userName,
    modifier = modifier,
    actions =
      persistentListOf(
        RowAction(
          text = Strings.commonRevoke,
          icon = AktualIcons.Trash,
          background = revokeBackground,
          foreground = revokeBackground.contrastingTextColor(),
          isDestructive = true,
          onClick = { onAction(Revoke(user)) },
        ),
      ),
    isOpen = isOpen,
    onOpenChange = onOpenChange,
  ) { menuButton ->
    AccessRow(user = user, trailing = menuButton)
  }
}

/** Keep in sync with [ShimmerAccessRow] */
@Composable
internal fun AccessRow(
  user: AccessItem,
  modifier: Modifier = Modifier,
  onClick: (() -> Unit)? = null,
  onClickLabel: String? = null,
  trailing: @Composable () -> Unit = {},
) {
  CardRow(
    modifier = modifier.fillMaxWidth(),
    onClick = onClick,
    onClickLabel = onClickLabel,
    contentPadding = RowPadding,
    horizontalArrangement = Arrangement.spacedBy(Dimens.VeryLarge),
    verticalAlignment = CenterVertically,
  ) {
    UserAvatar(name = user.displayName ?: user.userName)

    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = user.displayName ?: user.userName,
        style = NameStyle,
        color = colors.tableText,
        maxLines = 1,
        overflow = Ellipsis,
      )

      if (user.displayName != null) {
        Text(
          text = user.userName,
          style = UserNameStyle,
          color = colors.textTertiary,
          maxLines = 1,
          overflow = Ellipsis,
        )
      }
    }

    if (user.isOwner || user.isCurrentUser) {
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(ChipDefaults.Spacing),
        verticalArrangement = Arrangement.spacedBy(ChipDefaults.Spacing),
      ) {
        if (user.isCurrentUser) UserChip(text = Strings.usersYou)
        if (user.isOwner) UserChip(text = Strings.userAccessOwner)
      }
    }

    trailing()
  }
}

@Composable
private fun ShimmerAccessRow(shimmer: Shimmer, modifier: Modifier = Modifier) {
  CardRow(
    modifier = modifier.fillMaxWidth(),
    contentPadding = RowPadding,
    horizontalArrangement = Arrangement.spacedBy(Dimens.VeryLarge),
    verticalAlignment = CenterVertically,
  ) {
    ShimmerBlock(modifier = Modifier.size(AvatarSize).shimmer(shimmer), shape = CircleShape)

    Column(modifier = Modifier.weight(1f).shimmer(shimmer)) {
      ShimmerLine(style = NameStyle, modifier = Modifier.fillMaxWidth(fraction = 0.45f))
      ShimmerLine(style = UserNameStyle, modifier = Modifier.fillMaxWidth(fraction = 0.25f))
    }

    RowMenuButtonSpacer()
  }
}

private const val ACCESS_DOCS_URL =
  "https://actualbudget.org/docs/config/multi-user#user-access-management"

internal val PREVIEW_ACCESS_OWNER =
  AccessItem(
    id = UserId("1"),
    userName = "alice",
    displayName = "Alice",
    isOwner = true,
    isCurrentUser = true,
  )

internal val PREVIEW_ACCESS_USER =
  AccessItem(
    id = UserId("2"),
    userName = "bob",
    displayName = null,
    isOwner = false,
    isCurrentUser = false,
  )

@PortraitPreview
@Composable
private fun PreviewUserAccessScaffold(
  @PreviewParameter(UserAccessStateProvider::class) params: ColorParams<UserAccessState>,
) = PreviewWithColorParams(params) { UserAccessScaffold(state = this, onAction = {}) }

private class UserAccessStateProvider :
  ColorParamsProvider<UserAccessState>(
    "Loaded" to
      AccessLoaded(
        users = persistentListOf(PREVIEW_ACCESS_OWNER, PREVIEW_ACCESS_USER),
        available = persistentListOf(),
      ),
    "Loading" to AccessLoading,
    "Unsupported" to AccessUnsupported,
    "Not synced" to AccessNotSynced,
    "Failure" to AccessFailure("file-denied"),
  )

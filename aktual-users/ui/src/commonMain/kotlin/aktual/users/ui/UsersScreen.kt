package aktual.users.ui

import aktual.api.model.admin.UserId
import aktual.core.icons.Add
import aktual.core.icons.AktualIcons
import aktual.core.icons.Refresh
import aktual.core.icons.Trash
import aktual.core.l10n.Strings
import aktual.core.model.PossibleRole
import aktual.core.nav.BackNavigator
import aktual.core.ui.AktualFab
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.BottomSpacing
import aktual.core.ui.CardRow
import aktual.core.ui.Chip
import aktual.core.ui.ChipColors
import aktual.core.ui.ChipDefaults
import aktual.core.ui.ColorParameters
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.CornerFabs
import aktual.core.ui.Dimens
import aktual.core.ui.FabClearance
import aktual.core.ui.FailureAction
import aktual.core.ui.FailureScreen
import aktual.core.ui.NavBackIconButton
import aktual.core.ui.NoticeBanner
import aktual.core.ui.OnAction
import aktual.core.ui.PageBackground
import aktual.core.ui.PortraitPreview
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.PreviewWithColors
import aktual.core.ui.ShimmerBlock
import aktual.core.ui.ShimmerChip
import aktual.core.ui.ShimmerLine
import aktual.core.ui.SwipeAction
import aktual.core.ui.SwipeToReveal
import aktual.core.ui.contrastingTextColor
import aktual.core.ui.hazedTopBar
import aktual.core.ui.hazedTopBarContent
import aktual.core.ui.hazedTopBarContentPadding
import aktual.core.ui.isScrollingUp
import aktual.core.ui.rememberHazedTopBarState
import aktual.core.ui.scrollbar
import aktual.core.ui.transparentTopAppBarColors
import aktual.theme.Colors
import aktual.users.vm.Empty
import aktual.users.vm.Failure
import aktual.users.vm.Loaded
import aktual.users.vm.Loading
import aktual.users.vm.Unsupported
import aktual.users.vm.UserItem
import aktual.users.vm.UsersState
import aktual.users.vm.UsersViewModel
import alakazam.compose.VerticalSpacer
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment.Companion.Center
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight.Companion.W600
import androidx.compose.ui.text.style.TextOverflow.Companion.Ellipsis
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.valentinilk.shimmer.Shimmer
import com.valentinilk.shimmer.ShimmerBounds.Window
import com.valentinilk.shimmer.rememberShimmer
import com.valentinilk.shimmer.shimmer
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.collections.immutable.persistentListOf

@Composable
internal fun UsersScreen(
  back: BackNavigator,
  modifier: Modifier = Modifier,
  viewModel: UsersViewModel = metroViewModel(),
) {
  val state by viewModel.state.collectAsStateWithLifecycle()
  val sheet by viewModel.sheet.collectAsStateWithLifecycle()
  val uriHandler = LocalUriHandler.current

  UsersScaffold(
    modifier = modifier,
    state = state,
    onAction = { action ->
      when (action) {
        NavBack -> back()
        Retry -> viewModel.reload()
        LearnMore -> uriHandler.openUri(DOCS_URL)
        AddUser -> viewModel.add()
        is Edit -> viewModel.edit(action.user)
        is Delete -> viewModel.delete(action.user)
      }
    },
  )

  UsersSheets(
    sheet = sheet,
    onSave = viewModel::save,
    onConfirmDelete = viewModel::confirmDelete,
    onDismiss = viewModel::dismissSheet,
  )
}

@Composable
private fun UsersScaffold(
  state: UsersState,
  onAction: OnAction<UsersAction>,
  modifier: Modifier = Modifier,
) {
  val hazeState = rememberHazedTopBarState()
  val listState = rememberLazyListState()

  Scaffold(
    modifier = modifier.fillMaxSize(),
    topBar = {
      TopAppBar(
        modifier = Modifier.hazedTopBar(hazeState, listState),
        colors = colors.transparentTopAppBarColors(),
        navigationIcon = { NavBackIconButton(onClick = { onAction(NavBack) }) },
        title = { Text(text = Strings.usersTitle) },
      )
    },
  ) { innerPadding ->
    Box(modifier = Modifier.fillMaxSize()) {
      PageBackground()

      UsersContent(
        modifier = Modifier.hazedTopBarContent(hazeState, innerPadding),
        state = state,
        listState = listState,
        contentPadding = hazedTopBarContentPadding(hazeState, innerPadding),
        onAction = onAction,
      )

      CornerFabs(
        end = {
          AktualFab(
            text = Strings.usersFabAdd,
            icon = AktualIcons.Add,
            isVisible = state is Loaded || state is Empty,
            isExpanded = listState.isScrollingUp(),
            onClick = { onAction(AddUser) },
          )
        },
      )
    }
  }
}

@Composable
private fun UsersContent(
  state: UsersState,
  listState: LazyListState,
  contentPadding: PaddingValues,
  onAction: OnAction<UsersAction>,
  modifier: Modifier = Modifier,
) {
  when (state) {
    Unsupported -> {
      FailureScreen(
        modifier = modifier.padding(contentPadding),
        title = Strings.usersUnsupported,
        reason = Strings.usersUnsupportedMessage,
        icon = null,
        action = null,
      )
    }

    is Failure -> {
      FailureScreen(
        modifier = modifier.padding(contentPadding),
        title = Strings.usersFailure,
        reason = state.cause ?: Strings.usersFailureDefault,
        action =
          FailureAction(
            text = { Strings.syncRetry },
            icon = AktualIcons.Refresh,
            onClick = { onAction(Retry) },
          ),
      )
    }

    Empty -> {
      FailureScreen(
        modifier = modifier.padding(contentPadding),
        title = Strings.usersEmpty,
        reason = Strings.usersMessage,
        icon = null,
        action = null,
      )
    }

    Loading,
    is Loaded -> {
      // Only one row may be swiped open at a time
      var openId by remember { mutableStateOf<UserId?>(null) }
      val shimmer = rememberShimmer(Window)

      LazyColumn(
        modifier =
          modifier
            .fillMaxSize()
            .padding(horizontal = Dimens.ScreenPadding)
            .scrollbar(listState, contentPadding),
        state = listState,
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(Dimens.ListItemSpacing),
      ) {
        item(key = "banner") {
          NoticeBanner(
            modifier = Modifier.padding(top = Dimens.ScreenPadding),
            text = Strings.usersMessage,
            onClick = { onAction(LearnMore) },
          )
        }

        if (state is Loaded) {
          items(state.users, key = { it.id.value }) { user ->
            SwipeableUserRow(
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
          items(count = 3) { ShimmerUserRow(shimmer) }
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

@Composable
private fun SwipeableUserRow(
  user: UserItem,
  isOpen: Boolean,
  onOpenChange: (Boolean) -> Unit,
  onAction: OnAction<UsersAction>,
  modifier: Modifier = Modifier,
) {
  // The server won't delete its owner, and deleting yourself would end your own session
  if (user.isOwner || user.isCurrentUser) {
    UserRow(modifier = modifier, user = user, onClick = { onAction(Edit(user)) })
    return
  }

  val deleteBackground = colors.errorText
  SwipeToReveal(
    modifier = modifier,
    actions =
      persistentListOf(
        SwipeAction(
          text = Strings.usersDelete,
          icon = AktualIcons.Trash,
          background = deleteBackground,
          foreground = deleteBackground.contrastingTextColor(),
          onClick = { onAction(Delete(user)) },
        ),
      ),
    isOpen = isOpen,
    onOpenChange = onOpenChange,
  ) {
    UserRow(user = user, onClick = { onAction(Edit(user)) })
  }
}

/** Keep in sync with [ShimmerUserRow] */
@Composable
private fun UserRow(user: UserItem, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
  CardRow(
    modifier = modifier.fillMaxWidth(),
    onClick = onClick,
    onClickLabel = Strings.usersEditClickLabel,
    contentPadding = RowPadding,
    horizontalArrangement = Arrangement.spacedBy(Dimens.VeryLarge),
    verticalAlignment = CenterVertically,
  ) {
    Avatar(user)

    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(Dimens.Medium),
    ) {
      Column {
        Text(
          text = user.displayName ?: user.userName,
          style = NameStyle,
          color = if (user.isEnabled) colors.tableText else colors.textTertiary,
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

      if (user.isOwner || !user.isEnabled || user.isCurrentUser) {
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(ChipDefaults.Spacing),
          verticalArrangement = Arrangement.spacedBy(ChipDefaults.Spacing),
        ) {
          if (user.isCurrentUser) UserChip(text = Strings.usersYou)
          if (user.isOwner) UserChip(text = Strings.usersOwner)
          if (!user.isEnabled) UserChip(text = Strings.usersDisabled)
        }
      }
    }

    UserChip(text = user.role.label(), chipColors = user.role.chipColors())
  }
}

@Composable
private fun Avatar(user: UserItem, modifier: Modifier = Modifier) {
  Box(
    modifier = modifier.size(AvatarSize).background(colors.border, CircleShape),
    contentAlignment = Center,
  ) {
    Text(
      text = (user.displayName ?: user.userName).take(1).uppercase(),
      style = typography.titleMedium,
      color = if (user.isEnabled) colors.pillText else colors.textTertiary,
    )
  }
}

@Composable
private fun UserChip(
  text: String,
  chipColors: ChipColors = ChipDefaults.colors(background = colors.border),
) = Chip(text = text, size = Small, textStyle = ChipTextStyle, colors = chipColors)

@Composable
@ReadOnlyComposable
private fun PossibleRole?.chipColors(): ChipColors =
  with(colors) {
    when (this@chipColors) {
      Admin -> ChipDefaults.colors(background = accentSubtle, content = accentSubtleText)
      Basic -> ChipDefaults.colors(background = noticeBackgroundLight, content = noticeText)
      Unknown,
      null -> ChipDefaults.colors(background = border, content = textTertiary)
    }
  }

private val ChipTextStyle
  @Composable @ReadOnlyComposable get() = typography.labelMedium

@Composable
internal fun PossibleRole?.label(): String =
  when (this) {
    Admin -> Strings.usersRoleAdmin
    Basic -> Strings.usersRoleBasic
    Unknown,
    null -> Strings.usersRoleNone
  }

@Composable
private fun ShimmerUserRow(shimmer: Shimmer, modifier: Modifier = Modifier) {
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

    ShimmerChip(
      textStyle = ChipTextStyle,
      size = Small,
      modifier = Modifier.width(48.dp).shimmer(shimmer),
    )
  }
}

private const val DOCS_URL = "https://actualbudget.org/docs/config/multi-user/"

private val RowPadding = PaddingValues(horizontal = 15.dp, vertical = 12.dp)
private val AvatarSize = 36.dp

private val NameStyle
  @Composable @ReadOnlyComposable get() = typography.bodyLarge.copy(fontWeight = W600)

private val UserNameStyle
  @Composable @ReadOnlyComposable get() = typography.bodySmall

@Preview
@Composable
private fun PreviewUserRow(
  @PreviewParameter(UserRowProvider::class) params: ColorParams<UserItem>,
) = PreviewWithColorParams(params) { UserRow(user = this, modifier = Modifier.width(360.dp)) }

@Preview
@Composable
private fun PreviewShimmerUserRow(@PreviewParameter(ColorParameters::class) colors: Colors) =
  PreviewWithColors(colors) {
    ShimmerUserRow(shimmer = rememberShimmer(Window), modifier = Modifier.width(360.dp))
  }

private class UserRowProvider :
  ColorParamsProvider<UserItem>(
    PREVIEW_OWNER,
    PREVIEW_BASIC,
    PREVIEW_BASIC.copy(
      displayName = "Friedrich Wilhelm Vennegoor of Hesselink III",
      isEnabled = true,
    ),
    PREVIEW_BASIC.copy(role = null, isEnabled = true),
  )

@PortraitPreview
@Composable
private fun PreviewUsersScaffold(
  @PreviewParameter(UsersStateProvider::class) params: ColorParams<UsersState>,
) = PreviewWithColorParams(params) { UsersScaffold(state = this, onAction = {}) }

private val PREVIEW_OWNER =
  UserItem(
    id = UserId("1"),
    userName = "alice",
    displayName = "Alice",
    role = Admin,
    isEnabled = true,
    isOwner = true,
    isCurrentUser = true,
  )

private val PREVIEW_BASIC =
  UserItem(
    id = UserId("2"),
    userName = "bob",
    displayName = null,
    role = Basic,
    isEnabled = false,
    isOwner = false,
    isCurrentUser = false,
  )

private class UsersStateProvider :
  ColorParamsProvider<UsersState>(
    Loaded(persistentListOf(PREVIEW_OWNER, PREVIEW_BASIC)),
    Loading,
    Empty,
    Unsupported,
    Failure("unauthorized"),
  )

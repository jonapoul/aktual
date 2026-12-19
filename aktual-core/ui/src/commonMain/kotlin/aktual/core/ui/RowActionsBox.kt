package aktual.core.ui

import aktual.core.icons.AktualIcons
import aktual.core.icons.DotsHorizontalTriple
import aktual.core.icons.Pencil1
import aktual.core.icons.Trash
import aktual.core.l10n.Strings
import aktual.core.ui.AktualTheme.colors
import aktual.theme.Colors
import androidx.compose.animation.core.EaseOutBack
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.anchoredDraggable
import androidx.compose.foundation.gestures.animateTo
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment.Companion.CenterHorizontally
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.compose.ui.util.fastForEach
import androidx.compose.ui.util.fastForEachIndexed
import kotlin.math.roundToInt
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * A row with [actions]. Depending on [LocalRowActions], they're revealed by swiping [content] left,
 * or listed in a menu opened by the button passed to [content], which is empty when swiping. Put
 * that button at the row's end. Right-clicking opens the menu either way.
 *
 * Only one item in a list should be swiped open at a time, so the caller holds [isOpen] and updates
 * it from [onOpenChange]. [content] needs an opaque background.
 *
 * @param name describes the row on its menu button, if it has a name
 * @param openOnLongPress for rows with no room for the menu button. Only applies in menu mode
 */
@Composable
@Suppress("ContentSlotReused") // The setting can't change while a row is showing
fun RowActionsBox(
  name: String?,
  actions: ImmutableList<RowAction>,
  isOpen: Boolean,
  onOpenChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
  shape: Shape = CardShape,
  openOnLongPress: Boolean = false,
  content: @Composable BoxScope.(menuButton: @Composable () -> Unit) -> Unit,
) {
  val mode = LocalRowActions.current
  val haptics = LocalHapticFeedback.current
  var isMenuOpen by remember { mutableStateOf(false) }
  var pressPosition by remember { mutableStateOf(IntOffset.Zero) }
  val openFromLongPress = {
    haptics.performHapticFeedback(LongPress)
    isMenuOpen = true
  }

  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .clip(shape)
        .menuPress(
          onPress = { pressPosition = it.round() },
          onSecondaryPress = { isMenuOpen = true },
          onLongPress = openFromLongPress.takeIf { openOnLongPress && mode == Menu },
        )
        .semantics { customActions = actions.map(RowAction::toAccessibilityAction) },
  ) {
    when (mode) {
      Swipe ->
        SwipeableContent(actions = actions, isOpen = isOpen, onOpenChange = onOpenChange) {
          content {}
        }
      Menu -> content { MenuButton(name = name, actions = actions) }
    }

    // Anchors the menu at the press
    Box(modifier = Modifier.offset { pressPosition }) {
      ActionsMenu(actions = actions, isOpen = isMenuOpen, onDismiss = { isMenuOpen = false })
    }
  }
}

/** The room a row's menu button takes up, which is none when swiping. */
val RowMenuButtonSpace: Dp
  @Composable
  @ReadOnlyComposable
  get() =
    when (LocalRowActions.current) {
      Swipe -> 0.dp
      Menu -> MenuButtonSize
    }

/** Stands in for the menu button on rows without actions, to line them up with the others. */
@Composable
fun RowMenuButtonSpacer(modifier: Modifier = Modifier) {
  if (LocalRowActions.current == Menu) Spacer(modifier.size(MenuButtonSize))
}

@Composable
private fun MenuButton(name: String?, actions: ImmutableList<RowAction>) {
  var isOpen by remember { mutableStateOf(false) }
  Box {
    AktualIconButton(
      modifier = Modifier.size(MenuButtonSize),
      imageVector = AktualIcons.DotsHorizontalTriple,
      contentDescription = name?.let { Strings.commonOptionsFor(it) } ?: Strings.commonOptions,
      onClick = { isOpen = true },
    )
    ActionsMenu(actions = actions, isOpen = isOpen, onDismiss = { isOpen = false })
  }
}

@Composable
private fun BoxScope.SwipeableContent(
  actions: ImmutableList<RowAction>,
  isOpen: Boolean,
  onOpenChange: (Boolean) -> Unit,
  content: @Composable BoxScope.() -> Unit,
) {
  val openOffsetPx = with(LocalDensity.current) { (SwipeButtonWidth * actions.size).toPx() }
  val swipeState =
    remember(openOffsetPx) {
      AnchoredDraggableState<SwipeState>(initialValue = if (isOpen) Open else Closed).apply {
        updateAnchors(
          DraggableAnchors {
            SwipeState.Closed at 0f
            SwipeState.Open at -openOffsetPx
          },
        )
      }
    }

  val currentOnOpenChange by rememberUpdatedState(onOpenChange)
  val currentIsOpen by rememberUpdatedState(isOpen)
  val interactionSource = remember { MutableInteractionSource() }

  // One effect, as lists compose and dispose many of these while scrolling
  LaunchedEffect(swipeState, interactionSource) {
    // Tell the parent when this item settles, so it can keep only one item open
    launch {
      snapshotFlow { swipeState.settledValue }
        .collect { settled -> currentOnOpenChange(settled == Open) }
    }

    // Claim the open slot as soon as a drag starts, so any other open item closes straight away
    launch {
      interactionSource.interactions.collect { interaction ->
        if (interaction is DragInteraction.Start) currentOnOpenChange(true)
      }
    }

    launch {
      snapshotFlow { currentIsOpen }
        .collectLatest { open ->
          if (!open && swipeState.currentValue != Closed) swipeState.animateTo(Closed)
        }
    }
  }

  val revealedPx = { swipeState.offset.let { x -> if (x.isNaN()) 0f else -x } }

  Row(modifier = Modifier.matchParentSize(), horizontalArrangement = Arrangement.End) {
    actions.fastForEachIndexed { index, action ->
      SwipeButton(
        action = action,
        revealedPx = revealedPx,
        indexFromEnd = actions.lastIndex - index,
        // The content's trailing corners are rounded, so bleed the first button under them
        bleed = if (index == 0) SwipeButtonBleed else 0.dp,
      )
    }
  }

  Box(
    modifier =
      Modifier.offset {
          val x = swipeState.offset
          IntOffset(x = if (x.isNaN()) 0 else x.roundToInt(), y = 0)
        }
        .anchoredDraggable(
          state = swipeState,
          orientation = Horizontal,
          interactionSource = interactionSource,
        ),
    content = content,
  )
}

@Composable
private fun ActionsMenu(
  actions: ImmutableList<RowAction>,
  isOpen: Boolean,
  onDismiss: () -> Unit,
) =
  AktualDropdownMenu(expanded = isOpen, onDismissRequest = onDismiss) {
    actions.fastForEach { action ->
      AktualDropdownMenuItem(
        text = action.text,
        leadingIcon = action.icon,
        color = if (action.isDestructive) colors.errorText else colors.menuItemText,
        onClick = {
          onDismiss()
          action.onClick()
        },
      )
    }
  }

private fun RowAction.toAccessibilityAction() =
  CustomAccessibilityAction(text) {
    onClick()
    true
  }

@Immutable
value class RowAction(
  val text: String,
  val icon: ImageVector,
  val background: Color,
  val foreground: Color,
  // Deletes or removes something, so it's red in the menu
  val isDestructive: Boolean = false,
  val onClick: () -> Unit,
)

// Resting positions of the content: closed, or swiped left to reveal the actions
private enum class SwipeState {
  Closed,
  Open,
}

@Composable
private fun SwipeButton(
  action: RowAction,
  revealedPx: () -> Float,
  indexFromEnd: Int,
  bleed: Dp,
) {
  val widthPx = with(LocalDensity.current) { SwipeButtonWidth.toPx() }

  // 0 while hidden behind the content, 1 once fully uncovered. Buttons nearer the end uncover first
  fun progress() = ((revealedPx() - indexFromEnd * widthPx) / widthPx).coerceIn(0f, 1f)

  Column(
    modifier =
      Modifier.fillMaxHeight()
        .width(SwipeButtonWidth)
        .drawBehind {
          // Otherwise it shows through the anti-aliased edge of the closed content
          if (revealedPx() <= 0f) return@drawBehind
          val bleedPx = bleed.toPx()
          drawRect(
            color = action.background,
            topLeft = Offset(x = -bleedPx, y = 0f),
            size = Size(width = size.width + bleedPx, height = size.height),
          )
        }
        .clickable(onClick = action.onClick),
    horizontalAlignment = CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    // Pops in with a slight overshoot and a twist as the content slides away
    Icon(
      modifier =
        Modifier.graphicsLayer {
          val progress = progress()
          val scale = EaseOutBack.transform(progress)
          alpha = progress
          scaleX = scale
          scaleY = scale
          rotationZ = (1f - progress) * -ICON_TWIST_DEGREES
        },
      imageVector = action.icon,
      contentDescription = null,
      tint = action.foreground,
    )

    Text(
      modifier =
        Modifier.graphicsLayer {
          val progress = progress()
          alpha = progress
          translationY = (1f - progress) * LabelRise.toPx()
        },
      text = action.text,
      color = action.foreground,
      textAlign = Center,
    )
  }
}

private const val ICON_TWIST_DEGREES = 90f
private val LabelRise = 8.dp
private val MenuButtonSize = 40.dp
private val SwipeButtonWidth = 80.dp
private val SwipeButtonBleed = 24.dp

@Preview
@Composable
private fun PreviewRowActionsBox(@PreviewParameter(ColorParameters::class) colors: Colors) =
  PreviewWithColors(colors) {
    RowActionsBox(
      name = "Row",
      actions =
        persistentListOf(
          RowAction("Rename", AktualIcons.Pencil1, colors.background, colors.tableText) {},
          RowAction(
            "Delete",
            AktualIcons.Trash,
            colors.errorText,
            colors.errorText.contrastingTextColor(),
          ) {},
        ),
      isOpen = false,
      onOpenChange = {},
    ) {
      Box(Modifier.fillMaxWidth().height(64.dp).background(colors.background))
    }
  }

# aktual-core:ui

Shared Compose components and theming.

## Material wrappers

The `Aktual*` composables (`AktualButton`, `AktualTextField`, `AktualTopAppBar`, ...) wrap Material3 ones. Outside this module, use the wrapper: the `WrappedMaterialImport` detekt rule flags imports of the wrapped Material3 composables. If a wrapper lacks a parameter you need, add it to the wrapper. When wrapping another Material3 composable, add it to the rule's `REPLACEMENTS` map.

## AktualTheme

`AktualTheme` is the single entry point for UI tokens. Read tokens from it rather than hardcoding values:

- `AktualTheme.colors` - theme colors (`Colors` from `aktual-theme`). Composable, since it depends on the active theme.
- `AktualTheme.typography` - Material `Typography` built in `AktualTypography.kt` with the Inter font. Composable.
- `AktualTheme.textSizes`, `lineHeights`, `letterSpacings` - `sp` scales in `TextSizes.kt`, `LineHeights.kt` and `LetterSpacings.kt`. Not composable, so they work in top-level vals and default params.

## Text tokens

Never write a raw `N.sp` for a font size, line height or letter spacing. Import the scale statically and use the nearest entry, e.g. `import aktual.core.ui.AktualTheme.textSizes`, then `textSizes.small`. If no entry fits, add one to the scale's file rather than hardcoding. Only sizes computed at runtime (like in `ScaleToFitText`) use `.sp` directly.

Spacing uses `Dimens` (dp), not `AktualTheme`.

## Fonts and separators

- Don't use `FontFamily.Monospace`, except for preformatted text that relies on fixed-width alignment: log messages and stack traces. Elsewhere use the Inter feature helpers in `FontFeatures.kt`: `TextStyle.tabular()` for numbers that should line up (times, sizes, columns), `TextStyle.disambiguated()` for code and IDs (formulas, API keys). Names and prose get plain Inter.
- Never join text with a ` · ` dot separator. Lay the pieces out as separate `Text`s with spacing, or use natural punctuation: commas (`joinToString()`), parentheses (`Queries (3)`), or `; ` when the items can contain commas.

## Top bars

Use `AktualTopAppBar` (`AktualTopAppBar.kt`), not Material's `TopAppBar`. It's transparent, and shrinks to 48dp when the window is short, like a phone in landscape. Custom toolbars use `topAppBarHeight()` to match.

In those short windows it also hides while the content scrolls down and returns on scrolling up. Pass `scrollBehavior = hazeState.scrollBehavior` to `AktualTopAppBar`, `hazedTopBar(hazeState, listState)` as its modifier, and `hazedTopBarContent` to the content. With the `scrollOffset` overload of `hazedTopBar`, pass `scrollable` too, returning null while the bar should stay on screen, like when it holds a search field.

Budget screens that can be the root of a tab's stack (list screens opened from the sidebar) use `NavDrawerOrBackIconButton()` as their navigation icon. It shows a back button when the screen was pushed onto the stack, and the drawer button at the root (nothing when the sidebar is pinned). `BudgetNavRail` provides the back action through `LocalNavBack`, so these screens don't take a `BackNavigator` for it.

## Labels

Section labels, card titles and table headers are sentence case. Don't `uppercase()` them or add letter spacing.

Text standing in for a missing value, like "No payee" or "Nothing", is italic and subdued so it doesn't read as a real value.

## Cards
Use the `CardColumn` (column) or `CardRow` composable for card containers, passing `contentPadding` and `onClick` rather than chaining `padding`/`clickable` yourself. `Modifier.card` is for cases `CardColumn` can't cover, like applying the card style conditionally or adding `shimmer()` after the padding.

## Setting rows

For a card of settings (label on the left, value or switch on the right), use `SectionLabel` above a card holding `SettingRow`s separated by `SettingDivider`s, all from `SettingRows.kt`. `SettingRow` adds the trailing chevron when it's clickable.

## Sheets

Lay out a bottom sheet's page with `SheetPage` (`SheetPage.kt`): a title, the content, and an optional row of `buttons`. Use `EditorSheet` when it edits one value with cancel and confirm. Don't build the title, 16dp margins and button row yourself.

For a list of single choices with a leading radio button, use `RadioOptionRow` (`RadioOptionRow.kt`) in a `selectableGroup()` column. Indent content under a row by `RadioOptionTextInset` to line it up with the row's text.

When deleting something from a list, do it straight away with an undo snackbar if it can be restored, like anything tombstoned in the budget. Otherwise ask first with `ConfirmSheet` (`ConfirmSheet.kt`).

When something in a sheet leads to another sheet, show it as a page of the same one with `SheetHost` (`SheetHost.kt`) instead of closing the first and opening a second.

## Row actions

Put a list row's actions, like delete, in `RowActionsBox` (`RowActionsBox.kt`). The "Row actions" setting (`LocalRowActions`) decides whether they're swiped open or listed in a three-dot menu, defaulting to swipe on Android and the menu on desktop. Show the `menuButton` it passes to the content at the end of the row, and `RowMenuButtonSpacer` on the shimmer and on rows without actions, so they line up. Set `openOnLongPress` on rows with no room for the button. Right-click and screen reader actions come for free.

## Loading shimmers

- Build placeholders from `ShimmerLine` (a bar the height of one line of a `TextStyle`), `ShimmerBlock` (icons, switches, charts) and `ShimmerChip` (`Shimmer.kt`). Don't hardcode bar heights in dp. Pass `ShimmerLine` the same font size and weight as the text it replaces.
- Lay the shimmer out like the loaded content: same rows and sections, built from the real composable's padding and size constants, in the same file so they can stay private. Compare the two previews side by side.
- Put `.shimmer()` on the content, not on a card or anything else with a background, or the background fades too. Share one `rememberShimmer(Window)` between the pieces so they shimmer in step.

## Failure and empty states

Use `FailureScreen` (or `FailureCard` inside a list) for load failures and empty lists. Pick the icon to match the cause:

- Local load failures: the default `AlertTriangle`.
- Server or network failures: `CloudWarning`.
- An entity that wasn't found: `MaterialIcons.SearchOff`.
- Empty lists, and states where the server or budget can't support a feature: the feature's own icon (e.g. `Tag`, `Calendar3`, `Servers`) with `tone = Neutral`, so they aren't drawn in warning colours. Pass `icon = null` when an icon would be too heavy, like an info card in a settings list.

## Buttons

Use `AktualButton` and `AktualIconButton` (`AktualButtons.kt`), picking a `ButtonKind` (`Primary`, `Normal`, `Bare`, `Tonal`, `Destructive`) and passing `isLoading` rather than building a spinner yourself. Pass `variant = Secondary` (`ButtonVariant`) for the less prominent option next to a filled button, e.g. cancel beside save: transparent body with the kind's colour on the border and text. Only drop to `BasicTextButton` / `BasicIconButton` for colours no kind covers.

Button colours take an `InteractionState` (`Idle`, `Hovered`, `Pressed`, from `InteractionSource.collectInteractionState()`), not a pressed flag. Like upstream, hover uses the theme's `*Hover` tokens, and pressed goes a step further (`buttonBareBackgroundActive` for bare, `highlighted(...)` of the hover colour otherwise), so touch still shows a clear press. The ripple's own hover layer is off (`ripple(enableHoverIndication = false)`) so it doesn't stack on top. When writing an `IconButtonColorProvider`, give each state its own colour with `state.pick(idle, hovered, pressed)`.

Other clickables get hover from `hoverIndication(color)` (`HoverIndication.kt`): a fill under the content while hovered, plus the ripple for presses. `AktualTheme` provides it as `LocalIndication` with the translucent `buttonBareBackgroundHover`, so a plain `Modifier.clickable` / `selectable` needs nothing extra. Where the surface is known, pass the matching upstream token instead (`tableRowBackgroundHover` in `SettingRow`, `menuItemBackgroundHover` in `AktualDropdownMenuItem`, `sidebarItemBackgroundHover` for the sidebar). Don't pass `indication = ripple()`, which brings back Material's hover layer. An opaque hover colour hides any background drawn before the clickable, so put a translucent highlight like a selected state after it.

In `AktualAlertDialog` button slots (and `AktualDatePickerDialog` confirm/dismiss slots), use `DialogTextButton` instead: tinted text with no background, picking a `DialogButtonKind` (`Normal` for cancel/dismiss, `Primary` for confirm, `Destructive` for delete/discard).

## Edit screens

Screens that edit an entity with unsaved-change tracking use the pieces in `EditScreens.kt`. Put `EditFabs` along the bottom of the screen's `Box` (above the snackbar host if it has one, then `BottomSpacing`): an icon-only undo FAB at the start that reverts the edits and stays on the screen, and save at the end. Show each only when it has something to do (`isSaveVisible` / `isDiscardVisible`), passing `isExpanded = scrollState.isScrollingUp()`. Use `BackOrDiscardButton` in the toolbar: a back button that turns into a red cross once there are changes. The cross and `BackHandler` open `DiscardChangesDialog` (pass the screen's own strings), then leave. If a text field's `TextFieldState` lives in the UI, reset it alongside the view model's revert. End the scroll content with `FabClearance` + `BottomSpacing` so the last item can scroll out from under the FABs. `EditRuleScreen` is the reference.

## FABs

Put a list screen's main action (create, add) and its search in floating action buttons, not the top bar. Place them with `SearchCornerFabs` (`CornerFabs.kt`) as the last child of the screen's `Box`, passing `isFaded = !listState.isScrollingUp()`, with an `AktualFab` in `end` using `isExpanded = listState.isScrollingUp()` so it collapses to a faded icon while scrolling down. Its search FAB expands across the screen into a search field and hides the end FAB, with back closing it. Search in place rather than on a separate screen: keep the query in the list's view model, filter there, and put the trimmed query in the success state so items can bold matches with `rememberHighlighted`. Give the `Scaffold` `imePadding()` and call `HideKeyboardOnScroll` and `ScrollToTopOnNewQuery`. Screens without in-place search use `CornerFabs` directly, e.g. with just an `AktualFab` in `end`. Keep the end FAB's label to one word (`Create`, `Add`): the screen title gives the context. Add a `<feature>_fab_create` string if the longer one is used elsewhere. Toggle FABs with `isVisible` rather than an `if`, so they slide in and out with the shared animation. Hide the create FAB when the empty state has its own create button. End the scroll content with `FabClearance` + `BottomSpacing`. `ListSchedulesScreen` is the reference.

## Scrollbars

On a screen whose content scrolls behind the hazed top bar and the app's bottom bars, pass its `contentPadding` to `scrollbar(listState, contentPadding)` or `verticalScrollWithBar(scrollState, contentPadding)`, so the thumb stays in the visible area. Pass `Zero` when only the bottom bars overlap it. `ListSchedulesScreen` is the reference.

## Content width

Forms, settings and lists of plain rows shouldn't stretch across a wide window. Use the helpers in `ContentWidth.kt`: `Modifier.limitContentWidth()` on a scrolling `Column`, after the scroll modifier and its content padding, or `LimitedWidthBox` around a `LazyColumn`, which passes it the `contentPadding` to use so the list still scrolls from the margins. Forms and settings use `FormMaxWidth` (640dp), lists `ListMaxWidth` (840dp). Screens that use the extra width (budget, transactions, reports, two-pane layouts) don't.

## Progress indicators

Use `AktualProgressIndicator` (`AktualProgressIndicator.kt`), not Material's `CircularProgressIndicator`. Pass `size` rather than `Modifier.size`, so the stroke scales with it. Defaults to `colors.text`. For a whole loading screen, use `LoadingScreen(modifier)`, which fills the space and centres the indicator.

## Tooltips

Use `AktualTooltip` (`AktualTooltip.kt`) for an icon button that shows text when tapped, not Material's `TooltipBox`, whose popup lets taps outside it through on desktop. For a "?" beside a label explaining it, use `AktualHelpTooltip(text)`, which takes no more room than its 16dp icon.

## Showing and hiding content

Use `CapturedAnimatedVisibility` when the content depends on state that goes away as it hides, like an error, a validation message or a sealed state's panel (`visible = failure != null`, then `failure?.let { ... }` inside). It drops the content from composition straight away and animates a snapshot of its last frame, so there's no need to remember the last value for the exit. `SyncBudgetSheet` is the reference. Keep plain `AnimatedVisibility` for content that must stay live while it leaves: interactive pieces (FABs, keypads, editors), content with its own animations, items in lazy lists, and anything using `AnimatedVisibilityScope` or the `RowScope` / `ColumnScope` overloads. For a plain `Boolean` toggle over static content, either works.

## Snackbars

Show snackbars through `AktualSnackbarHost`, or `LocalSnackbars` for ones that should outlive the screen. Pick the colour with `showNoticeSnackbar` (confirmations, undo prompts and other neutral messages, like upstream's `message` notifications), `showWarningSnackbar` or `showErrorSnackbar`. The `UnthemedSnackbar` detekt rule flags plain `showSnackbar`. Snackbars can be swiped away.

## Action handlers

Screens take a single `onAction: OnAction<FooAction>` for their sealed action type. Don't declare a per-screen `fun interface FooActionHandler`.

## Icon changes

When an icon depends on state, use `AnimatedIcon` (`AnimatedIcon.kt`) rather than `Icon`, so the swap fades and scales. `AktualIconButton`, `BasicIconButton`'s default content, `AktualButton` and `AktualFab` already do this. For expand/collapse chevrons use `ExpandChevron` (`ExpandChevron.kt`) instead of rotating a `CheveronDown` yourself, passing `style = DownToUp` for ones that flip rather than turn. Animate a state-dependent tint with `animateColorAsState`.

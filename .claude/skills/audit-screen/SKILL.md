---
name: audit-screen
description: Audit the visual design of an existing Aktual screen or component (spacing, color, icons, copy, type, layout, details, motion) and fix what's agreed. Use when asked to audit, polish, tidy up or improve the look of a screen. Not for building new screens, performance or bug hunting.
argument-hint: "<screen name or path>"
---

Audit how a screen looks, report the problems, then fix the ones the user agrees to. Adapted from [unslop](https://github.com/heydamir/unslop) by Damir Sokolovsky ([@heydamir](https://x.com/heydamir)), [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/), rewritten for Compose and Aktual's design system.

`aktual-core/ui/CLAUDE.md` wins wherever it differs from this file. Read it first. Colors come from Actual's themes, the font is Inter and icons follow upstream, so none of those are up for redesign.

## 1. Look at the screen

- `$ARGUMENTS` names the screen. Find its `Screen`/`Scaffold` composable, then read every composable it renders, including shared ones from `components` modules and `aktual-core:ui`.
- Cover all its states: loading, empty, failure, success, and any dialogs or sheets.
- Work from the code, its `@Preview`s, and any screenshot the user gave. Don't write screenshot tests to check the UI, since the user validates visuals. If something can't be judged from code, say so in the report.

## 2. Audit

Go through each group and note every problem with its `file:line`.

**Spacing**
- Paddings and gaps come from `Dimens` where a value fits, and sit on a 4dp grid otherwise. 2dp is fine inside small controls. Flag one-offs like `7.dp` or `13.dp` unless they centre something. The 6dp and 10dp corner radii in `Shapes.kt` are deliberate. As spacing, move 6dp and 10dp to the nearest step unless that looks wrong.
- Equal things are equal: rows in a list share a height and gap, sibling cards share a padding.
- Gaps inside a group are smaller than gaps between groups. A section label sits closer to its own items than to the section above.
- Icons, labels and numbers each line up in one column, with numbers aligned to the end.

**Color**
- Everything comes from `AktualTheme.colors`, using the token meant for that surface (`tableText` in tables, `pageText` on the page).
- At most three text roles per surface: normal, light/subdued, and accent.
- The accent marks the main action, the selection or the one number that matters. If everything is highlighted, nothing is.
- Red, green and warning colors carry meaning, never decoration.
- No gradients, glows or colored shadows. The shared haze and `WavyBackground` are deliberate, so leave them.

**Icons**
- Icons in the same role share one size and take the color of the text beside them.
- Drop icons that add nothing, like one on every section label.

**Copy**
- Short labels, sentence case, no exclamation marks, no hype, no trailing full stop on labels, buttons or titles.
- A change says what it compares to: `3 fewer than last month`, not `-3`.
- Don't reword strings that match upstream Actual's wording without pointing that out.

**Type**
- A few sizes and weights per screen. Flag neighbouring sizes doing the same job, like `small` beside `smallPlus`.
- Hierarchy comes from size and color before weight. No italics for emphasis, but keep them on text standing in for a missing value ("No payee", "Nothing").
- Numbers that line up use `tabular()`, and amounts share one format.

**Layout**
- One primary action per screen, at most one secondary beside it.
- It works on a narrow phone, in landscape, and on a wide desktop window. Long names and large amounts don't clip or push things off screen.

**Details**
- Shapes come from `Shapes.kt`. An inner radius is no bigger than the outer one around it.
- Shared components are used instead of local copies: cards, setting rows, buttons, FABs, shimmers, failure states.
- The shimmer matches the loaded layout.
- One main chart per screen, clearly the biggest. The series that matters gets the accent and the rest stay quiet, unless color is needed to tell them apart. Gridlines and axis labels are muted.

**Motion**
- Nothing loops unless it shows live work, like syncing or loading.
- Appearing and changing content uses the shared animations (`CapturedAnimatedVisibility`, `AnimatedIcon`, `ExpandChevron`).

## 3. Report and stop

Decide honestly how much is wrong. If the screen is already good, say so, suggest two or three small refinements at most, and stop. Never change a good screen just to make it different.

Otherwise list the findings in the reply, most noticeable first: the problem, where it is, and the exact fix (`13.dp` to `Dimens.VeryLarge`). Keep these separate:
- **Fixes**: clear breaks of the rules above.
- **Ideas**: matters of taste and bigger layout changes.
- **Shared**: fixes in shared components, which change other screens too. Name the other screens affected.

Ask which to apply and wait, unless the user already said to go ahead. In that case apply only the fixes local to the screen.

## 4. Fix

- Work in the order of the groups above, since spacing changes how everything after it reads.
- Keep the features, content and order of sections. Don't replace removed decoration with new decoration.
- Change strings in `aktual-core:l10n`, not in the composable.
- Update the shimmer and previews to match.
- Run the checks from `.claude/CLAUDE.md`. If a screen in `docs/img` changed, regenerate it as the root `CLAUDE.md` describes.

Finish with a few lines on what changed and what to look at by eye.

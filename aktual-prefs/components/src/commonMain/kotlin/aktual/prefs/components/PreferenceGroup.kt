package aktual.prefs.components

import aktual.core.icons.AktualIcons
import aktual.core.icons.InformationOutline
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.ColorParameters
import aktual.core.ui.Dimens
import aktual.core.ui.PreviewWithColors
import aktual.core.ui.ProvideSurfaceColor
import aktual.core.ui.RounderCardShape
import aktual.core.ui.SectionLabel
import aktual.core.ui.disabledIf
import aktual.theme.Colors
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay

// Title of the group a child item is in. Child items drop their own card background so they share
// the group's
internal val LocalPreferenceGroupTitle = compositionLocalOf<String?> { null }

// A card of preference items under a SectionLabel and optional subtitle, with dividers between the
// items
@Composable
fun PreferenceGroup(
  title: String,
  modifier: Modifier = Modifier,
  subtitle: String? = null,
  enabled: Boolean = true,
  actions: (@Composable RowScope.() -> Unit)? = null,
  content: @Composable () -> Unit,
) {
  val background = colors.settingsCardBackground
  Column(
    modifier =
      modifier
        .fillMaxWidth()
        .clip(RounderCardShape)
        .background(background, RounderCardShape)
        .border(1.dp, colors.settingsCardBorder, RounderCardShape)
        .then(highlightModifier(groupTitle = null, title = title, background = background))
        .padding(Dimens.Large),
  ) {
    Row(
      modifier = Modifier.padding(start = Dimens.Large, top = Dimens.Large),
      verticalAlignment = CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        SectionLabel(text = title, color = colors.tableHeaderText.disabledIf(!enabled))
        if (subtitle != null) {
          Text(
            modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = Dimens.Large),
            text = subtitle,
            style = typography.labelMedium,
            color = colors.settingsCardTextSubdued,
          )
        }
      }
      if (actions != null) Row(content = actions)
    }

    ProvideSurfaceColor(background) {
      CompositionLocalProvider(LocalPreferenceGroupTitle provides title) {
        DividedColumn(dividerColor = colors.settingsCardBorder, content = content)
      }
    }
  }
}

// Stacks the children with a divider above each one after the first, skipping any of zero height
@Composable
private fun DividedColumn(dividerColor: Color, content: @Composable () -> Unit) {
  var dividerOffsets by remember { mutableStateOf(IntArray(0)) }
  Layout(
    content = content,
    modifier =
      Modifier.fillMaxWidth().drawWithContent {
        drawContent()
        val inset = DividerInset.toPx()
        val stroke = DividerThickness.toPx()
        dividerOffsets.forEach { y ->
          drawLine(
            color = dividerColor,
            start = Offset(inset, y.toFloat()),
            end = Offset(size.width - inset, y.toFloat()),
            strokeWidth = stroke,
          )
        }
      },
  ) { measurables, constraints ->
    val childConstraints = constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity)
    val placeables = measurables.map { it.measure(childConstraints) }
    val width =
      placeables.maxOfOrNull { it.width }?.coerceIn(constraints.minWidth, constraints.maxWidth)
        ?: constraints.minWidth
    val height =
      placeables.sumOf { it.height }.coerceIn(constraints.minHeight, constraints.maxHeight)

    val offsets = mutableListOf<Int>()
    var y = 0
    placeables.forEach { placeable ->
      if (y > 0 && placeable.height > 0) offsets += y
      y += placeable.height
    }
    val newOffsets = offsets.toIntArray()
    if (!newOffsets.contentEquals(dividerOffsets)) dividerOffsets = newOffsets

    layout(width, height) {
      var top = 0
      placeables.forEach { placeable ->
        placeable.placeRelative(x = 0, y = top)
        top += placeable.height
      }
    }
  }
}

private val DividerInset = Dimens.Large
private val DividerThickness = 1.dp

@Preview
@Composable
private fun PreviewPreferenceGroup(@PreviewParameter(ColorParameters::class) colors: Colors) =
  PreviewWithColors(colors) {
    PreferenceGroup(title = DOODAD_GROUP) {
      BooleanPreferenceItem(
        value = true,
        onValueChange = {},
        title = DOODAD_TOGGLE,
        subtitle = "Turns the doodad on and off",
        icon = AktualIcons.InformationOutline,
      )
      BooleanPreferenceItem(
        value = false,
        onValueChange = {},
        title = "Disabled child",
        subtitle = null,
        icon = null,
        enabled = false,
      )
    }
  }

// Loops the highlight on and off. Run it in interactive mode to see the fade
@Preview
@Composable
private fun PreviewHighlightAnimation(@PreviewParameter(ColorParameters::class) colors: Colors) =
  PreviewWithColors(colors) {
    var isHighlighted by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
      while (true) {
        delay(1.seconds)
        isHighlighted = !isHighlighted
      }
    }

    val highlighter = remember {
      PreferenceHighlighter(group = DOODAD_GROUP, title = DOODAD_TOGGLE, onFinish = {})
    }
    CompositionLocalProvider(
      LocalPreferenceHighlighter provides highlighter.takeIf { isHighlighted },
    ) {
      DoodadGroup()
    }
  }

@Composable
private fun DoodadGroup() =
  PreferenceGroup(title = DOODAD_GROUP) {
    BooleanPreferenceItem(
      value = true,
      onValueChange = {},
      title = DOODAD_TOGGLE,
      subtitle = "Turns the doodad on and off",
      icon = AktualIcons.InformationOutline,
    )
    BooleanPreferenceItem(
      value = false,
      onValueChange = {},
      title = "Another doodad",
      subtitle = null,
      icon = null,
    )
  }

private const val DOODAD_GROUP = "Doodad settings"
private const val DOODAD_TOGGLE = "Enable the doodad"

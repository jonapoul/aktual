package aktual.core.ui

import aktual.core.icons.AktualIcons
import aktual.core.icons.CheveronRight
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.theme.Colors
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp

@Composable
fun SectionLabel(
  text: String,
  modifier: Modifier = Modifier,
  color: Color = colors.tableHeaderText,
) =
  Text(
    modifier = modifier.padding(start = 4.dp, end = 4.dp, bottom = 8.dp),
    text = text,
    style = typography.labelMedium,
    fontWeight = SemiBold,
    color = color,
  )

// The chevron slides in and out with [showChevron], so rows can change between viewing and editing
@Composable
fun SettingRow(
  onClick: (() -> Unit)?,
  modifier: Modifier = Modifier,
  verticalAlignment: Alignment.Vertical = CenterVertically,
  showChevron: Boolean = onClick != null,
  content: @Composable RowScope.() -> Unit,
) =
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .heightIn(min = 56.dp)
        .then(
          if (onClick == null) {
            Modifier
          } else {
            Modifier.clickable(
              interactionSource = null,
              indication = hoverIndication(colors.tableRowBackgroundHover),
              onClick = onClick,
            )
          },
        )
        .padding(horizontal = Dimens.Huge, vertical = Dimens.Large),
    verticalAlignment = verticalAlignment,
  ) {
    Row(
      modifier = Modifier.weight(1f),
      verticalAlignment = verticalAlignment,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      content = content,
    )
    AnimatedVisibility(
      visible = showChevron,
      enter = fadeIn() + expandHorizontally(),
      exit = fadeOut() + shrinkHorizontally(),
    ) {
      Icon(
        modifier = Modifier.padding(start = 12.dp).size(CHEVRON_SIZE),
        imageVector = AktualIcons.CheveronRight,
        contentDescription = null,
        tint = colors.tableHeaderText,
      )
    }
  }

@Composable
fun SettingDivider(modifier: Modifier = Modifier) =
  Box(
    modifier =
      modifier
        .padding(horizontal = Dimens.Huge)
        .fillMaxWidth()
        .height(1.dp)
        .background(colors.border),
  )

private val CHEVRON_SIZE = 20.dp

@Preview
@Composable
private fun PreviewSettingRows(@PreviewParameter(ColorParameters::class) colors: Colors) =
  PreviewWithColors(colors) {
    Column(modifier = Modifier.padding(Dimens.ScreenPadding)) {
      SectionLabel("Section label")
      Column(modifier = Modifier.clip(CardShape).background(colors.background)) {
        SettingRow(onClick = {}) {
          Text(
            modifier = Modifier.weight(1f),
            text = "Clickable",
            style = typography.bodyLarge,
            color = colors.tableText,
          )
          Text(text = "Value", style = typography.bodyMedium, color = colors.tableHeaderText)
        }
        SettingDivider()
        SettingRow(onClick = null) {
          Text(text = "Not clickable", style = typography.bodyLarge, color = colors.tableText)
        }
        SettingDivider()
        SettingRow(onClick = {}, showChevron = false) {
          Text(text = "No chevron", style = typography.bodyLarge, color = colors.tableText)
        }
      }
    }
  }

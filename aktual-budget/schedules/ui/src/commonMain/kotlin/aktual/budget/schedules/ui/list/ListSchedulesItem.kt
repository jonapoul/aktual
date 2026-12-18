package aktual.budget.schedules.ui.list

import aktual.budget.schedules.components.ScheduleStatusBadge
import aktual.budget.schedules.domain.Schedule
import aktual.budget.schedules.domain.amountPrefix
import aktual.core.l10n.Strings
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.AnimatedFlowRow
import aktual.core.ui.AnimatedFlowRowSpacing
import aktual.core.ui.ColorParameters
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.PreviewWithColors
import aktual.core.ui.RowMenuButtonSpacer
import aktual.core.ui.RowShape
import aktual.core.ui.ShimmerChip
import aktual.core.ui.ShimmerLine
import aktual.core.ui.formatted
import aktual.core.ui.formattedString
import aktual.core.ui.redacted
import aktual.core.ui.rememberHighlighted
import aktual.theme.Colors
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import com.valentinilk.shimmer.rememberShimmer
import com.valentinilk.shimmer.shimmer

/** Keep in sync with [ShimmerListSchedulesItem] */
@Composable
internal fun ListSchedulesItem(
  schedule: Schedule,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  query: String = "",
  menuButton: @Composable () -> Unit = { RowMenuButtonSpacer() },
) {
  val amountPrefix = schedule.amountOp.amountPrefix()
  val amountStr = amountPrefix + schedule.amount.formattedString(includeSign = true)
  val textColor = if (schedule.isCompleted) colors.textTertiary else colors.text

  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .clip(RowShape)
        .background(colors.background, RowShape)
        .border(Hairline, colors.border, RowShape)
        .clickable(onClick = onClick)
        .padding(ListSchedulesDS.itemCardPadding),
    horizontalArrangement = Arrangement.spacedBy(ListSchedulesDS.itemHorizontalSpacing),
    verticalAlignment = CenterVertically,
  ) {
    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(ListSchedulesDS.itemContentSpacing),
    ) {
      Row(
        horizontalArrangement = Arrangement.spacedBy(ListSchedulesDS.itemHorizontalSpacing),
        verticalAlignment = CenterVertically,
      ) {
        Text(
          modifier = Modifier.weight(1f),
          text =
            schedule.name?.let { rememberHighlighted(it, query) }
              ?: AnnotatedString(Strings.commonUnnamedSchedule),
          style = typography.bodyMedium,
          fontWeight = SemiBold,
          color = if (schedule.name != null) textColor else colors.textTertiary,
          maxLines = 1,
          overflow = Ellipsis,
        )

        ScheduleStatusBadge(schedule.status)
      }

      AnimatedFlowRow(horizontalSpacing = ListSchedulesDS.itemDetailSpacing) {
        item {
          LabelValue(
            label = Strings.listSchedulesLabelPayee,
            value = schedule.payeeName,
            valueColor = textColor,
            query = query,
          )
        }
        item {
          LabelValue(
            label = Strings.listSchedulesLabelAccount,
            value = schedule.accountName,
            valueColor = textColor,
            query = query,
          )
        }

        item {
          LabelValue(
            label = Strings.listSchedulesLabelAmount,
            value = amountStr,
            valueColor =
              when {
                schedule.isCompleted -> textColor
                schedule.amount.isPositive() -> colors.numberPositive
                else -> colors.numberNegative
              },
          )
        }

        item {
          LabelValue(
            label = Strings.listSchedulesLabelNext,
            value = schedule.nextDate.formatted(),
            valueColor = textColor,
          )
        }
      }
    }

    menuButton()
  }
}

@Composable
private fun LabelValue(
  label: String,
  value: String,
  modifier: Modifier = Modifier,
  valueColor: Color = colors.text,
  query: String = "",
) {
  Row(
    modifier = modifier,
    horizontalArrangement = Arrangement.spacedBy(ListSchedulesDS.itemContentSpacing),
    verticalAlignment = CenterVertically,
  ) {
    Text(label, style = typography.bodySmall, color = colors.textTertiary)
    Text(
      modifier = Modifier.weight(1f, fill = false),
      text = rememberHighlighted(value, query).redacted(),
      style = typography.bodySmall,
      color = valueColor,
      maxLines = 1,
      overflow = Ellipsis,
    )
  }
}

/** Keep in sync with [ListSchedulesItem] */
@Composable
internal fun ShimmerListSchedulesItem(modifier: Modifier = Modifier) {
  val shimmer = rememberShimmer(Window)
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .clip(RowShape)
        .background(colors.background, RowShape)
        .border(Hairline, colors.border, RowShape)
        .padding(ListSchedulesDS.itemCardPadding)
        .shimmer(shimmer),
    horizontalArrangement = Arrangement.spacedBy(ListSchedulesDS.itemHorizontalSpacing),
    verticalAlignment = CenterVertically,
  ) {
    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(ListSchedulesDS.itemContentSpacing),
    ) {
      Row(
        horizontalArrangement = Arrangement.spacedBy(ListSchedulesDS.itemHorizontalSpacing),
        verticalAlignment = CenterVertically,
      ) {
        Box(Modifier.weight(1f)) {
          ShimmerLine(typography.bodyMedium, Modifier.fillMaxWidth(fraction = 0.45f))
        }
        ShimmerChip(typography.labelSmall, Modifier.width(56.dp), size = Small)
      }

      // The label/value pairs usually wrap onto two lines
      Column(verticalArrangement = Arrangement.spacedBy(AnimatedFlowRowSpacing)) {
        ShimmerLine(typography.bodySmall, Modifier.fillMaxWidth(fraction = 0.85f))
        ShimmerLine(typography.bodySmall, Modifier.fillMaxWidth(fraction = 0.75f))
      }
    }

    RowMenuButtonSpacer()
  }
}

@Preview
@Composable
private fun PreviewListItem(
  @PreviewParameter(SchedulesProvider::class) params: ColorParams<Schedule>,
) = PreviewWithColorParams(params) { ListSchedulesItem(schedule = this, onClick = {}) }

private class SchedulesProvider :
  ColorParamsProvider<Schedule>(
    "Schedule A" to ListSchedulesPreview.scheduleA,
    "Schedule B" to ListSchedulesPreview.scheduleB,
    "Completed" to ListSchedulesPreview.scheduleCompleted,
  )

@Preview
@Composable
private fun PreviewLoadingListItem(@PreviewParameter(ColorParameters::class) colors: Colors) =
  PreviewWithColors(colors) { ShimmerListSchedulesItem() }

package aktual.budget.schedules.ui.edit

import aktual.core.ui.Dimens
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.unit.dp

internal object EditScheduleDS {
  val sectionSpacing = Dimens.VeryHuge
  val fieldSpacing = Dimens.VeryLarge
  val badgeSpacing = Dimens.VeryLarge
  val dayWidth = 36.dp
  val changedEdge = 3.dp

  // Lines up with SettingRow's content
  val rowPadding = PaddingValues(horizontal = Dimens.Huge, vertical = Dimens.VeryLarge)

  // Matches SectionLabel's padding
  val sectionLabelPadding =
    PaddingValues(start = Dimens.Medium, end = Dimens.Medium, bottom = Dimens.Large)

  // AktualTextField's minimum height
  val shimmerNameHeight = 40.dp
  val shimmerBadgeWidth = 72.dp
  val shimmerBadgeHeight = 22.dp
  val shimmerLabelWidth = 80.dp
  val shimmerValueWidth = 110.dp
}

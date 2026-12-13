package aktual.budget.tags.ui.list

import aktual.core.ui.Dimens
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.unit.dp

internal object ListTagsDS {
  val itemPadding = PaddingValues(horizontal = Dimens.VeryLarge, vertical = Dimens.Large)
  val itemHorizontalSpacing = Dimens.Large
  val itemContentSpacing = Dimens.Medium
  const val HIDDEN_ALPHA = 0.5f

  val shimmerChipWidth = 88.dp
  const val SHIMMER_ITEMS = 10
}

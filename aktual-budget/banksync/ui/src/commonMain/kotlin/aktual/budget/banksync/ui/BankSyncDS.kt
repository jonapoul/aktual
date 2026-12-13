package aktual.budget.banksync.ui

import aktual.core.ui.Dimens
import aktual.core.ui.padding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.unit.dp

internal object BankSyncDS {
  val headerPadding =
    PaddingValues(
      start = Dimens.Medium,
      end = Dimens.Medium,
      top = Dimens.VeryLarge,
      bottom = Dimens.Medium,
    )
  val headerSpacing = Dimens.Large

  val itemHorizontalSpacing = Dimens.Large
  val flagPadding = Dimens.VeryLarge
  val itemCardPadding = Dimens.VeryLarge.padding
  val itemContentSpacing = Dimens.Small

  val progressSize = 20.dp

  val shimmerChipWidth = 48.dp

  val settingsItemSpacing = Dimens.VeryLarge
  val settingsFieldSpacing = Dimens.VeryLarge
  val settingsLabelSpacing = Dimens.Large
  val settingsTogglePadding = Dimens.Large.padding

  val shimmerToggleHeight = 40.dp
  val shimmerGroupPadding = Dimens.VeryLarge
  val shimmerIconSize = 24.dp
  val shimmerDropDownHeight = 48.dp
  val shimmerSwitchWidth = 52.dp
  val shimmerSwitchHeight = 32.dp
  const val SHIMMER_ACCOUNT_ITEMS = 5
  const val SHIMMER_MAPPED_FIELDS = 3
  const val SHIMMER_OPTIONS = 5
}

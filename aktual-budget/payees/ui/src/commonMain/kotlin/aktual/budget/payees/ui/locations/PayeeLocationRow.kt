package aktual.budget.payees.ui.locations

import aktual.budget.payees.ui.AddressText
import aktual.budget.payees.ui.text
import aktual.budget.payees.vm.locations.PayeeLocationItem
import aktual.core.icons.AktualIcons
import aktual.core.icons.CheveronRight
import aktual.core.icons.Location
import aktual.core.icons.Trash
import aktual.core.l10n.Strings
import aktual.core.model.Coordinates
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.ColorParameters
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.LocalDateFormatter
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.PreviewWithColors
import aktual.core.ui.RowAction
import aktual.core.ui.RowActionsBox
import aktual.core.ui.RowMenuButtonSpacer
import aktual.core.ui.RowShape
import aktual.core.ui.ShimmerLine
import aktual.core.ui.contrastingTextColor
import aktual.core.ui.rememberHighlighted
import aktual.core.ui.tableRow
import aktual.theme.Colors
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.valentinilk.shimmer.rememberShimmer
import com.valentinilk.shimmer.shimmer
import kotlinx.collections.immutable.persistentListOf

@Composable
internal fun SwipeablePayeeLocationRow(
  location: PayeeLocationItem,
  isOpen: Boolean,
  onOpenChange: (Boolean) -> Unit,
  onClick: () -> Unit,
  onDelete: () -> Unit,
  onRequestAddress: (Coordinates) -> Unit,
  modifier: Modifier = Modifier,
  query: String = "",
) {
  val deleteBackground = colors.errorText
  RowActionsBox(
    name = location.payeeName,
    actions =
      persistentListOf(
        RowAction(
          text = Strings.commonDelete,
          icon = AktualIcons.Trash,
          background = deleteBackground,
          foreground = deleteBackground.contrastingTextColor(),
          isDestructive = true,
          onClick = {
            onOpenChange(false)
            onDelete()
          },
        ),
      ),
    isOpen = isOpen,
    onOpenChange = onOpenChange,
    modifier = modifier,
    shape = RowShape,
  ) { menuButton ->
    PayeeLocationRow(
      location = location,
      menuButton = menuButton,
      onClick = onClick,
      onRequestAddress = onRequestAddress,
      query = query,
    )
  }
}

/** Keep in sync with [ShimmerPayeeLocationRow] */
@Composable
private fun PayeeLocationRow(
  location: PayeeLocationItem,
  onClick: () -> Unit,
  onRequestAddress: (Coordinates) -> Unit,
  modifier: Modifier = Modifier,
  query: String = "",
  menuButton: @Composable () -> Unit = { RowMenuButtonSpacer() },
) {
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .tableRow(colors)
        .clickable(onClickLabel = Strings.payeesEditLocationOpen, onClick = onClick)
        .padding(PayeeLocationsDS.itemPadding),
    horizontalArrangement = Arrangement.spacedBy(PayeeLocationsDS.itemHorizontalSpacing),
    verticalAlignment = CenterVertically,
  ) {
    Icon(
      imageVector = AktualIcons.Location,
      contentDescription = null,
      tint = colors.textTertiary,
    )

    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(PayeeLocationsDS.itemContentSpacing),
    ) {
      Text(
        text = rememberHighlighted(text = location.payeeName, query = query),
        style = typography.bodyLarge,
        color = colors.text,
        maxLines = 1,
        overflow = Ellipsis,
      )

      AddressText(
        address = location.address,
        coordinates = location.coordinates,
        onRequest = onRequestAddress,
        style = typography.bodyMedium,
      )

      Row {
        val date = location.date
        if (date != null) {
          Text(
            modifier = Modifier.wrapContentWidth(),
            text = LocalDateFormatter.current.format(date),
            style = typography.bodySmall,
            color = colors.textTertiary,
            overflow = Ellipsis,
          )
        }

        Text(
          modifier = Modifier.weight(1f),
          text = location.coordinates.text(),
          style = typography.bodySmall,
          color = colors.textTertiary,
          textAlign = End,
          overflow = Ellipsis,
        )
      }
    }

    Icon(
      modifier = Modifier.size(PayeeLocationsDS.chevronSize),
      imageVector = AktualIcons.CheveronRight,
      contentDescription = null,
      tint = colors.textTertiary,
    )

    menuButton()
  }
}

/** Keep in sync with [PayeeLocationRow] */
@Composable
internal fun ShimmerPayeeLocationRow(modifier: Modifier = Modifier) {
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .tableRow(colors)
        .padding(PayeeLocationsDS.itemPadding)
        .shimmer(rememberShimmer(Window)),
    horizontalArrangement = Arrangement.spacedBy(PayeeLocationsDS.itemHorizontalSpacing),
    verticalAlignment = CenterVertically,
  ) {
    Box(
      Modifier.size(PayeeLocationsDS.shimmerIconSize).background(colors.text, RowShape),
    )

    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(PayeeLocationsDS.itemContentSpacing),
    ) {
      ShimmerLine(typography.bodyLarge, Modifier.fillMaxWidth(fraction = 0.6f))
      ShimmerLine(typography.bodySmall, Modifier.fillMaxWidth(fraction = 0.3f))
      ShimmerLine(typography.bodySmall, Modifier.fillMaxWidth(fraction = 0.4f))
    }

    Box(Modifier.size(PayeeLocationsDS.chevronSize))

    RowMenuButtonSpacer()
  }
}

private class PayeeLocationRowProvider :
  ColorParamsProvider<PayeeLocationItem>(PayeeLocationsPreview.all)

@Preview
@Composable
private fun PreviewPayeeLocationRow(
  @PreviewParameter(PayeeLocationRowProvider::class) params: ColorParams<PayeeLocationItem>,
) =
  PreviewWithColorParams(params) {
    PayeeLocationRow(location = this, onClick = {}, onRequestAddress = {})
  }

@Preview
@Composable
private fun PreviewShimmerPayeeLocationRow(
  @PreviewParameter(ColorParameters::class) colors: Colors,
) = PreviewWithColors(colors) { ShimmerPayeeLocationRow() }

@Preview
@Composable
private fun PreviewSwipeablePayeeLocationRow(
  @PreviewParameter(SwipeableProvider::class) params: ColorParams<Boolean>,
) =
  PreviewWithColorParams(params) {
    SwipeablePayeeLocationRow(
      location = PayeeLocationsPreview.tesco,
      isOpen = this,
      onOpenChange = {},
      onClick = {},
      onDelete = {},
      onRequestAddress = {},
    )
  }

private class SwipeableProvider : ColorParamsProvider<Boolean>(false, true)

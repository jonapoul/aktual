package aktual.budget.transactions.ui

import aktual.budget.model.Amount
import aktual.budget.model.TransactionSort
import aktual.budget.transactions.domain.TransactionSection
import aktual.budget.transactions.vm.Transaction
import aktual.core.icons.material.MaterialIcons
import aktual.core.icons.material.Sort
import aktual.core.l10n.Plurals
import aktual.core.l10n.Strings
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.textSizes
import aktual.core.ui.ColorParameters
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.PreviewWithColors
import aktual.core.ui.ShimmerLine
import aktual.core.ui.formattedText
import aktual.core.ui.isCompactWidth
import aktual.core.ui.tabular
import aktual.theme.Colors
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import com.valentinilk.shimmer.rememberShimmer
import com.valentinilk.shimmer.shimmer

private val HeaderHeight = 24.dp
private val SortBarHeight = 40.dp
private val SortIconSize = 18.dp
private val NameShimmerWidth = 28.dp

// What a header says about its rows. Years have no count or total
@Immutable
internal data class SectionSummary(
  val section: TransactionSection,
  val count: Int? = null,
  val total: Amount? = null,
)

// In date order a row has no section of its own, and its year stands in for one
internal fun Transaction.sectionSummary(): SectionSummary =
  section?.let { SectionSummary(it.section, it.count, it.total) }
    ?: SectionSummary(TransactionSection.Year(date.year))

// Sits above the first row of each section in the list
@Composable
internal fun SectionHeader(
  summary: SectionSummary,
  field: TransactionSort.Field,
  modifier: Modifier = Modifier,
) =
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .height(HeaderHeight)
        .background(colors.tableHeaderBackground)
        .padding(horizontal = LocalLedgerDimens.current.rowEnd),
    verticalAlignment = CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Row(
      modifier = Modifier.weight(1f),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      SectionName(summary.section, field, Modifier.weight(1f, fill = false))
      if (summary.count != null) SectionCount(summary.count)
    }
    if (summary.total != null) SectionTotal(summary.total, fontWeight = SemiBold)
  }

// Pinned under the top bar, with the section that's scrolled to and the list's order, which opens
// the sort options. Shows a shimmer until there's a section
@Composable
internal fun SortBar(
  summary: SectionSummary?,
  sort: TransactionSort,
  onClickSort: () -> Unit,
  modifier: Modifier = Modifier,
  // Opens from the sort button
  menu: @Composable () -> Unit = {},
) =
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .height(SortBarHeight)
        .background(colors.tableHeaderBackground)
        .padding(start = LocalLedgerDimens.current.rowEnd),
    verticalAlignment = CenterVertically,
  ) {
    Row(
      modifier = Modifier.weight(1f),
      verticalAlignment = CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      if (summary == null) {
        ShimmerLine(
          modifier = Modifier.width(NameShimmerWidth).shimmer(rememberShimmer(Window)),
          style =
            LocalTextStyle.current.merge(fontSize = textSizes.extraSmall, fontWeight = SemiBold),
        )
      } else {
        SectionName(summary.section, sort.field, Modifier.weight(1f, fill = false))
        // No room for it on a phone
        if (summary.count != null && !isCompactWidth()) SectionCount(summary.count)
        if (summary.total != null) SectionTotal(summary.total, fontWeight = Normal)
      }
    }

    Box {
      SortButton(sort, onClickSort)
      menu()
    }
  }

@Composable
private fun SortButton(sort: TransactionSort, onClick: () -> Unit) {
  // Stands out when the list isn't in its usual order
  val color = if (sort == Default) colors.tableHeaderText else colors.accentText
  Row(
    modifier =
      Modifier.fillMaxHeight()
        .clickable(onClickLabel = Strings.commonSort, role = Button, onClick = onClick)
        .padding(horizontal = LocalLedgerDimens.current.rowEnd),
    verticalAlignment = CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Icon(
      modifier = Modifier.size(SortIconSize),
      imageVector = MaterialIcons.Sort,
      contentDescription = null,
      tint = color,
    )
    Text(
      text = sort.label(),
      fontSize = textSizes.smallPlus,
      fontWeight = Medium,
      color = color,
      maxLines = 1,
    )
  }
}

@Composable
private fun SectionName(
  section: TransactionSection,
  field: TransactionSort.Field,
  modifier: Modifier = Modifier,
) {
  val isMissing = section is Named && section.name == null
  HeaderText(
    modifier = modifier,
    text = AnnotatedString(section.label(field)),
    fontWeight = if (isMissing) Normal else SemiBold,
    isMissing = isMissing,
  )
}

@Composable
private fun SectionCount(count: Int) =
  HeaderText(
    text = AnnotatedString(Plurals.transactionsSectionCount(count, count)),
    fontWeight = Normal,
  )

@Composable
private fun SectionTotal(total: Amount, fontWeight: FontWeight) =
  HeaderText(text = total.formattedText(), fontWeight = fontWeight)

@Composable
private fun HeaderText(
  text: AnnotatedString,
  fontWeight: FontWeight,
  modifier: Modifier = Modifier,
  isMissing: Boolean = false,
) =
  Text(
    modifier = modifier,
    text = text,
    fontSize = textSizes.extraSmall,
    fontWeight = fontWeight,
    fontStyle = if (isMissing) Italic else null,
    color = colors.tableHeaderText,
    style = LocalTextStyle.current.tabular(),
    overflow = Ellipsis,
    maxLines = 1,
  )

private data class SectionParams(val summary: SectionSummary?, val sort: TransactionSort)

@Suppress("MagicNumber")
private class SectionProvider :
  ColorParamsProvider<SectionParams>(
    "Year" to SectionParams(SectionSummary(TransactionSection.Year(2026)), Default),
    "Oldest first" to
      SectionParams(
        SectionSummary(TransactionSection.Year(2025)),
        TransactionSort(Date, Ascending),
      ),
    "Category" to
      SectionParams(
        SectionSummary(TransactionSection.Named("Groceries"), count = 7, Amount(-243.18)),
        TransactionSort(Category),
      ),
    "No category" to
      SectionParams(
        SectionSummary(TransactionSection.Named(null), count = 1, Amount(-18.99)),
        TransactionSort(Category),
      ),
    "Long payee" to
      SectionParams(
        SectionSummary(
          TransactionSection.Named("A payee whose name is far too long to fit"),
          count = 12,
          Amount(-12_243.18),
        ),
        TransactionSort(Payee, Descending),
      ),
  )

@Preview
@Composable
private fun PreviewSectionHeader(
  @PreviewParameter(SectionProvider::class) params: ColorParams<SectionParams>,
) = PreviewWithColorParams(params) { summary?.let { SectionHeader(it, sort.field) } }

@Preview
@Composable
private fun PreviewSortBar(
  @PreviewParameter(SectionProvider::class) params: ColorParams<SectionParams>,
) = PreviewWithColorParams(params) { SortBar(summary, sort, onClickSort = {}) }

@Preview
@Composable
private fun PreviewSortBarLoading(@PreviewParameter(ColorParameters::class) colors: Colors) =
  PreviewWithColors(colors) { SortBar(summary = null, sort = Default, onClickSort = {}) }

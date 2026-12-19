@file:Suppress("MagicNumber")

package aktual.budget.home.ui

import aktual.budget.home.vm.ReportsCardState
import aktual.budget.home.vm.ReportsCardState.Loaded
import aktual.budget.model.Amount
import aktual.budget.model.DashboardPageId
import aktual.budget.model.WidgetId
import aktual.budget.reports.components.PinnedReportChart
import aktual.budget.reports.components.displayName
import aktual.budget.reports.vm.NetWorthData
import aktual.budget.reports.vm.dashboard.DashboardPage
import aktual.budget.reports.vm.pinned.PinnedReport
import aktual.budget.reports.vm.pinned.PinnedReports.Companion.MAX_PINNED_REPORTS
import aktual.budget.reports.vm.pinned.ReportPage
import aktual.budget.reports.vm.pinned.ReportSummary
import aktual.core.icons.Add
import aktual.core.icons.AktualIcons
import aktual.core.icons.Delete
import aktual.core.icons.material.MaterialIcons
import aktual.core.icons.material.SwapHoriz
import aktual.core.l10n.Plurals
import aktual.core.l10n.Strings
import aktual.core.ui.AktualIconButton
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.BottomSheetIcon
import aktual.core.ui.BottomSheetListItem
import aktual.core.ui.BottomSheetMessage
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.Dimens
import aktual.core.ui.HostedSheet
import aktual.core.ui.OnAction
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.SheetHost
import aktual.core.ui.verticalScrollWithBar
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement.spacedBy
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEach
import androidx.compose.ui.util.fastForEachIndexed
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.LocalDate

private val RowMinHeight = 48.dp

@Composable
internal fun ReportsCard(
  state: ReportsCardState,
  choices: ImmutableList<ReportPage>,
  onAction: OnAction<HomeAction>,
  modifier: Modifier = Modifier,
) {
  var isManaging by rememberSaveable { mutableStateOf(false) }

  HomeCard(modifier = modifier) {
    when (state) {
      Empty -> EmptyReports(onManage = { isManaging = true })
      Loading -> ShimmerReports()
      Failed -> CardError(message = Strings.homeReportsFailed, onAction = onAction)
      is Loaded ->
        ReportsContent(state = state, onAction = onAction, onManage = { isManaging = true })
    }
  }

  val managed =
    when (state) {
      is Loaded -> state
      Empty -> NoPinnedReports
      Loading,
      Failed -> null
    }
  if (isManaging && managed != null) {
    ManageReportsSheet(
      state = managed,
      choices = choices,
      onAction = onAction,
      onDismiss = { isManaging = false },
    )
  }
}

/** Keep in sync with [ShimmerReports] */
@Composable
private fun ReportsContent(
  state: Loaded,
  onAction: OnAction<HomeAction>,
  onManage: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier.fillMaxWidth()) {
    ReportsHeader(onManage = onManage)

    state.reports.fastForEachIndexed { index, report ->
      if (index > 0) HorizontalDivider(thickness = Hairline, color = colors.cardShadow)
      PinnedReportChart(
        modifier =
          Modifier.fillMaxWidth()
            .clickable { onAction(OpenReport(report.summary.id)) }
            .padding(horizontal = CardPadding - ChartInset),
        data = report.data,
      )
    }
  }
}

@Composable
private fun EmptyReports(onManage: () -> Unit, modifier: Modifier = Modifier) {
  Column(modifier = modifier.fillMaxWidth()) {
    ReportsHeader(onManage = onManage)

    Text(
      modifier = Modifier.padding(horizontal = CardPadding).padding(top = Dimens.Medium),
      text = Strings.homeReportsEmpty,
      style = typography.bodyMedium,
      color = colors.textTertiary,
    )
  }
}

/** Keep in sync with [ReportsContent] */
@Composable
private fun ShimmerReports(modifier: Modifier = Modifier) {
  Column(modifier = modifier.fillMaxWidth()) {
    ReportsHeader(onManage = null)
    PinnedReportChart(
      modifier = Modifier.fillMaxWidth().padding(horizontal = CardPadding - ChartInset),
      data = null,
    )
  }
}

@Composable
private fun ReportsHeader(onManage: (() -> Unit)?, modifier: Modifier = Modifier) {
  Row(
    modifier = modifier.fillMaxWidth().padding(horizontal = CardPadding),
    horizontalArrangement = spacedBy(Dimens.VeryLarge),
    verticalAlignment = CenterVertically,
  ) {
    CardTitle(modifier = Modifier.weight(1f), text = Strings.commonReports)

    if (onManage != null) {
      CardLink(text = Strings.homeReportsManage, onClick = onManage)
    }
  }
}

// Picking either fills a free slot or, with [replacing], takes that report's place
private sealed interface SheetPage {
  data object Pinned : SheetPage

  data class Picking(val replacing: WidgetId?) : SheetPage
}

@Composable
private fun ManageReportsSheet(
  state: Loaded,
  choices: ImmutableList<ReportPage>,
  onAction: OnAction<HomeAction>,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var page by remember { mutableStateOf<SheetPage>(Pinned) }

  SheetHost(modifier = modifier, onDismiss = onDismiss) { host ->
    when (val current = page) {
      Pinned ->
        HostedSheet(onDismiss = host.dismiss) {
          PinnedContent(
            state = state,
            onAction = onAction,
            onPick = { replacing -> page = SheetPage.Picking(replacing) },
          )
        }

      is Picking ->
        HostedSheet(onDismiss = { page = Pinned }) {
          PickerContent(
            choices = choices,
            pinned = state.reports,
            onPick = { id ->
              val replacing = current.replacing
              close {
                onAction(if (replacing == null) PinReport(id) else ReplaceReport(replacing, id))
              }
            },
          )
        }
    }
  }
}

@Composable
private fun PinnedContent(
  state: Loaded,
  onAction: OnAction<HomeAction>,
  onPick: (replacing: WidgetId?) -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.fillMaxWidth().verticalScrollWithBar().padding(bottom = Dimens.Huge),
  ) {
    SheetTitle(
      title = Strings.homeReportsSheetTitle,
      message = Plurals.homeReportsSheetMessage(MAX_PINNED_REPORTS, MAX_PINNED_REPORTS),
    )

    state.reports.fastForEach { report ->
      val name = report.summary.displayName()
      Row(
        modifier =
          Modifier.fillMaxWidth().heightIn(min = RowMinHeight).padding(start = Dimens.Huge),
        verticalAlignment = CenterVertically,
      ) {
        Text(
          modifier = Modifier.weight(1f),
          text = name,
          style = typography.bodyLarge,
          maxLines = 1,
          overflow = Ellipsis,
        )

        AktualIconButton(
          imageVector = MaterialIcons.SwapHoriz,
          contentDescription = Strings.homeReportsSwap(name),
          onClick = { onPick(report.summary.id) },
        )

        AktualIconButton(
          imageVector = AktualIcons.Delete,
          contentDescription = Strings.commonRemove(name),
          onClick = { onAction(UnpinReport(report.summary.id)) },
        )
      }
    }

    if (state.canPinMore) {
      BottomSheetListItem(
        label = Strings.homeReportsAdd,
        leadingContent = { BottomSheetIcon(AktualIcons.Add) },
        onClick = { onPick(null) },
      )
    }
  }
}

// Reports already on the home page aren't offered again
@Composable
private fun PickerContent(
  choices: ImmutableList<ReportPage>,
  pinned: ImmutableList<PinnedReport>,
  onPick: (WidgetId) -> Unit,
  modifier: Modifier = Modifier,
) {
  val available =
    remember(choices, pinned) {
      val pinnedIds = pinned.mapTo(HashSet()) { it.summary.id }
      choices
        .map { page ->
          page.copy(reports = page.reports.filter { it.id !in pinnedIds }.toImmutableList())
        }
        .filter { it.reports.isNotEmpty() }
        .toImmutableList()
    }

  Column(
    modifier = modifier.fillMaxWidth().verticalScrollWithBar().padding(bottom = Dimens.Huge),
  ) {
    SheetTitle(title = Strings.homeReportsChoose, message = null)

    if (available.isEmpty()) BottomSheetMessage(Strings.homeReportsNoneToChoose)

    available.fastForEach { page ->
      // A single page needs no heading
      if (available.size > 1) {
        Text(
          modifier =
            Modifier.padding(horizontal = Dimens.Huge).padding(top = Dimens.VeryLarge).semantics {
              heading()
            },
          text = page.page.name,
          style = typography.labelMedium,
          fontWeight = SemiBold,
          color = colors.textTertiary,
        )
      }

      page.reports.fastForEach { report ->
        BottomSheetListItem(
          label = report.displayName(),
          onClick = { onPick(report.id) },
        )
      }
    }
  }
}

@Composable
private fun SheetTitle(title: String, message: String?, modifier: Modifier = Modifier) {
  Column(
    modifier = modifier.padding(horizontal = Dimens.Huge).padding(bottom = Dimens.VeryLarge),
    verticalArrangement = spacedBy(Dimens.Medium),
  ) {
    Text(
      modifier = Modifier.semantics { heading() },
      text = title,
      style = typography.headlineSmall,
    )

    if (message != null) {
      Text(text = message, style = typography.bodyMedium, color = colors.textTertiary)
    }
  }
}

private val NoPinnedReports = Loaded(persistentListOf(), canPinMore = true)

// The chart pads itself, so the card's padding is trimmed to line it up with the header
private val ChartInset = Dimens.Large

private const val PREVIEW_NET_WORTH = "Net worth"
private const val PREVIEW_SAVINGS = "Savings"

private fun previewReport(id: String, name: String?) =
  PinnedReport(
    ReportSummary(WidgetId(id), NetWorth, name),
    NetWorthData(
      title = name,
      items =
        persistentMapOf(
          LocalDate(2026, 1, 1) to Amount(1_200_00),
          LocalDate(2026, 2, 1) to Amount(1_450_00),
          LocalDate(2026, 3, 1) to Amount(1_380_00),
          LocalDate(2026, 4, 1) to Amount(1_720_00),
        ),
    ),
  )

internal val PREVIEW_REPORTS =
  Loaded(
    reports =
      persistentListOf(previewReport("a", PREVIEW_NET_WORTH), previewReport("b", PREVIEW_SAVINGS)),
    canPinMore = true,
  )

internal val PREVIEW_REPORT_CHOICES =
  persistentListOf(
    ReportPage(
      DashboardPage(DashboardPageId("main"), "Main"),
      persistentListOf(
        ReportSummary(WidgetId("a"), NetWorth, PREVIEW_NET_WORTH),
        ReportSummary(WidgetId("b"), NetWorth, PREVIEW_SAVINGS),
        ReportSummary(WidgetId("c"), CashFlow, name = null),
      ),
    ),
  )

@Preview
@Composable
private fun PreviewReportsCard(
  @PreviewParameter(ReportsCardStateProvider::class) params: ColorParams<ReportsCardState>,
) =
  PreviewWithColorParams(params) {
    ReportsCard(
      modifier = Modifier.padding(Dimens.Huge),
      state = this,
      choices = PREVIEW_REPORT_CHOICES,
      onAction = {},
    )
  }

@Preview
@Composable
private fun PreviewPinnedContent(
  @PreviewParameter(PinnedContentProvider::class) params: ColorParams<Loaded>,
) =
  PreviewWithColorParams(params, isModal = true) {
    PinnedContent(state = this, onAction = {}, onPick = {})
  }

@Preview
@Composable
private fun PreviewPickerContent(
  @PreviewParameter(PickerContentProvider::class) params: ColorParams<ImmutableList<ReportPage>>,
) =
  PreviewWithColorParams(params, isModal = true) {
    PickerContent(choices = this, pinned = PREVIEW_REPORTS.reports, onPick = {})
  }

private class ReportsCardStateProvider :
  ColorParamsProvider<ReportsCardState>(PREVIEW_REPORTS, Empty, Loading, Failed)

private class PinnedContentProvider :
  ColorParamsProvider<Loaded>(
    "Loaded" to PREVIEW_REPORTS,
    "Full" to
      Loaded(
        reports =
          persistentListOf(
            previewReport("a", PREVIEW_NET_WORTH),
            previewReport("b", PREVIEW_SAVINGS),
            previewReport("c", name = null),
          ),
        canPinMore = false,
      ),
  )

private class PickerContentProvider :
  ColorParamsProvider<ImmutableList<ReportPage>>(
    "Choices" to PREVIEW_REPORT_CHOICES,
    "No choices" to persistentListOf(),
  )

package aktual.budget.reports.ui.dashboard

import aktual.budget.model.Amount
import aktual.budget.model.DashboardPageId
import aktual.budget.model.WidgetId
import aktual.budget.reports.ui.Action
import aktual.budget.reports.vm.ChartData
import aktual.budget.reports.vm.SummaryData
import aktual.budget.reports.vm.SummaryFontSizeMode
import aktual.budget.reports.vm.SummaryNumberSize
import aktual.budget.reports.vm.SummaryReportMeta
import aktual.budget.reports.vm.dashboard.DashboardItem
import aktual.budget.reports.vm.dashboard.DashboardPage
import aktual.test.setPreviewContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.isEqualTo
import assertk.assertions.isGreaterThan
import assertk.assertions.isLessThan
import kotlin.test.Test
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.flowOf
import kotlinx.datetime.LocalDate

class SummaryNumberSizeTest {
  private var cards by mutableStateOf<List<Card>>(emptyList())
  private val actions = mutableListOf<Action>()

  @Test
  fun `Matched cards share the smallest size in the grid`() = runComposeUiTest {
    // given
    cards = listOf(SHORT, LONG, SHORT.copy(id = "dynamic", amount = Amount(200), mode = Dynamic))

    // when
    setDashboard(isGrid = true)

    // then
    assertThat(fontSize("1.00")).isEqualTo(fontSize(LONG_TEXT))
    assertThat(fontSize("2.00")).isGreaterThan(fontSize("1.00"))
  }

  @Test
  fun `Matched cards grow when the longest stops matching`() = runComposeUiTest {
    // given
    cards = listOf(SHORT, LONG)
    setDashboard(isGrid = true)
    val matched = fontSize("1.00")

    // when
    cards = listOf(SHORT, LONG.copy(mode = Dynamic))
    waitForIdle()

    // then
    assertThat(fontSize("1.00")).isGreaterThan(matched)
    assertThat(fontSize(LONG_TEXT)).isEqualTo(matched)
  }

  @Test
  fun `Matched cards in the list fit the ones off screen`() = runComposeUiTest {
    // given
    val fillers = List(10) { SHORT.copy(id = "filler-$it", amount = Amount(200), mode = Dynamic) }
    cards = listOf(SHORT) + fillers
    setDashboard(isGrid = false)
    val alone = fontSize("1.00")

    // when
    cards = cards + LONG
    waitForIdle()

    // then
    onNodeWithText(LONG_TEXT).assertDoesNotExist()
    assertThat(fontSize("1.00")).isLessThan(alone)
  }

  @Test
  fun `Static cards use their own size, shrinking to fit`() = runComposeUiTest {
    // given
    cards = listOf(SHORT.copy(mode = Static, size = 24.0), LONG.copy(mode = Static, size = 90.0))

    // when
    setDashboard(isGrid = true)

    // then
    assertThat(fontSize("1.00")).isEqualTo(24f)
    assertThat(fontSize(LONG_TEXT)).isLessThan(90f)
  }

  @Test
  fun `Card menu changes the number size`() = runComposeUiTest {
    // given
    cards = listOf(SHORT)
    setDashboard(isGrid = true)

    // when
    onNodeWithText("1.00").performTouchInput { longClick() }
    onNodeWithText("Fixed size").performClick()

    // then
    assertThat(actions).contains(Action.SetNumberSize(WidgetId(SHORT.id), Static))
  }

  private fun ComposeUiTest.setDashboard(isGrid: Boolean) {
    val width = if (isGrid) 900.dp else 400.dp
    setPreviewContent {
      Box(modifier = Modifier.requiredSize(width = width, height = 700.dp)) {
        ReportsDashboardScaffold(
          pages = persistentListOf(PAGE),
          selectedPage = PAGE,
          items = cards.map { it.item() }.toImmutableList(),
          pinnedIds = persistentSetOf(),
          canPin = true,
          observer = { item -> flowOf(cards.first { it.id == item.id.value }.data()) },
          onAction = { actions += it },
          canShowGrid = isGrid,
        )
      }
    }
    waitForIdle()
  }

  private fun ComposeUiTest.fontSize(text: String): Float {
    val results = mutableListOf<TextLayoutResult>()
    // Leaves out the copies that are only measured, which can't be clicked
    val number = hasText(text) and hasAnyAncestor(hasClickAction())
    onNode(number, useUnmergedTree = true).performSemanticsAction(
      SemanticsActions.GetTextLayoutResult,
    ) {
      it(results)
    }
    return results.single().layoutInput.style.fontSize.value
  }

  private data class Card(
    val id: String,
    val amount: Amount,
    val mode: SummaryFontSizeMode,
    val x: Int = 0,
    val size: Double = 32.0,
  ) {
    fun item() =
      DashboardItem(
        id = WidgetId(id),
        x = x,
        y = 0,
        meta = SummaryReportMeta(fontSizeMode = mode, staticFontSize = size),
      )

    fun data(): ChartData =
      SummaryData.Sum(
        title = id,
        start = LocalDate(2026, 1, 1),
        end = LocalDate(2026, 1, 31),
        value = amount,
        numberSize = numberSize(),
      )

    private fun numberSize(): SummaryNumberSize =
      when (mode) {
        Matched -> Matched
        Static -> SummaryNumberSize.Static(size)
        Dynamic,
        Unknown -> Dynamic
      }
  }

  private companion object {
    const val LONG_TEXT = "123,456,789.00"
    val PAGE = DashboardPage(DashboardPageId("page"), "Main")
    val SHORT = Card("short", Amount(100), Matched)
    val LONG = Card("long", Amount(12_345_678_900), Matched, x = 4)
  }
}

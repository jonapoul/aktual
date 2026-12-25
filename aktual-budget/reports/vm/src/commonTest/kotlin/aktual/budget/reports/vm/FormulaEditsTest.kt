package aktual.budget.reports.vm

import aktual.budget.model.Condition
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import kotlin.test.Test
import kotlinx.datetime.YearMonth
import kotlinx.serialization.json.JsonNull

class FormulaEditsTest {
  @Test
  fun `New queries match everything in the current month moving with time`() {
    // when
    val edits = EDITS.withNewQuery("new", MONTH)

    // then
    assertThat(edits.queries.keys.toList()).containsExactly("a", "b", "new")
    assertThat(edits.queries.getValue("new"))
      .isEqualTo(FormulaQuery(emptyList(), And, TimeFrame(MONTH, MONTH, SlidingWindow)))
  }

  @Test
  fun `Changing a query keeps its place`() {
    // given
    val changed = QUERY.copy(conditionsOp = Or)

    // when
    val edits = EDITS.withQuery("a", changed)

    // then
    assertThat(edits.queries.keys.toList()).containsExactly("a", "b")
    assertThat(edits.queries.getValue("a")).isEqualTo(changed)
  }

  @Test
  fun `Renaming a query keeps its place`() {
    // when
    val edits = EDITS.withQueryRenamed("a", "z")

    // then
    assertThat(edits.queries.keys.toList()).containsExactly("z", "b")
    assertThat(edits.queries.getValue("z")).isEqualTo(QUERY)
  }

  @Test
  fun `Removing a query leaves the others`() {
    // when
    val edits = EDITS.withoutQuery("a")

    // then
    assertThat(edits.queries.keys.toList()).containsExactly("b")
  }

  @Test
  fun `Rebasing keeps edited fields and follows the rest`() {
    // given
    val draft = EDITS.copy(formula = "=2")
    val after = EDITS.copy(formula = "=3", showTitle = false)

    // when
    val rebased = draft.rebased(before = EDITS, after = after)

    // then
    assertThat(rebased).isEqualTo(after.copy(formula = "=2"))
  }

  @Test
  fun `Rebasing merges queries by name`() {
    // given
    val mine = QUERY.copy(conditionsOp = Or)
    val before = EDITS.withQuery("c", QUERY)
    val draft = before.withQuery("a", mine).withoutQuery("b").withQuery("mine", QUERY)
    val after = before.withoutQuery("a").withoutQuery("c").withQuery("theirs", QUERY)

    // when
    val rebased = draft.rebased(before = before, after = after)

    // then
    assertThat(rebased.queries.toMap())
      .isEqualTo(mapOf("a" to mine, "mine" to QUERY, "theirs" to QUERY))
  }

  @Test
  fun `Rebasing onto the saved draft leaves nothing changed`() {
    // given
    val draft = EDITS.withQueryRenamed("a", "z").withQuery("a", QUERY.copy(conditionsOp = Or))

    // when
    val rebased = draft.rebased(before = EDITS, after = draft)

    // then
    assertThat(rebased).isEqualTo(draft)
  }

  private companion object {
    val MONTH = YearMonth(2025, 6)
    val QUERY =
      FormulaQuery(listOf(Condition(Payee, Is, JsonNull)), conditionsOp = And, timeFrame = null)
    val EDITS =
      FormulaReportMeta(queries = mapOf("a" to QUERY, "b" to QUERY.copy(conditions = emptyList())))
        .toEdits()
  }
}

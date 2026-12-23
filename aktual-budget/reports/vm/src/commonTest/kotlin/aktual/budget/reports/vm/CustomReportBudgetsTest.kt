package aktual.budget.reports.vm

import aktual.budget.db.CustomReportAmounts
import aktual.budget.db.CustomReportBudgets
import aktual.budget.model.CategoryGroupId
import aktual.budget.model.CategoryId
import aktual.budget.model.Condition
import aktual.budget.model.Field
import aktual.budget.model.Operator
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.extracting
import assertk.assertions.isEmpty
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import kotlin.test.Test
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive

class CustomReportBudgetsTest {
  @Test
  fun `Positive budgets are assets and negative ones debts`() {
    val amounts = budgetAmounts(listOf(row("food", 500), row("fuel", -200)), emptyList(), And)
    assertThat(amounts)
      .extracting(CustomReportAmounts::assets, CustomReportAmounts::debts)
      .containsExactly(500L to 0L, 0L to -200L)
  }

  @Test
  fun `Category conditions match ids and names`() {
    assertThat(matching(condition(Category, Is, string("food")))).containsExactly("food")
    assertThat(matching(condition(Category, IsNot, string("food")))).containsExactly("fuel", "rent")
    assertThat(matching(condition(Category, OneOf, strings("food", "rent"))))
      .containsExactly("food", "rent")
    assertThat(matching(condition(Category, NotOneOf, strings("food"))))
      .containsExactly("fuel", "rent")
    assertThat(matching(condition(Category, Contains, string("FU")))).containsExactly("fuel")
    assertThat(matching(condition(Category, DoesNotContain, string("o"))))
      .containsExactly("fuel", "rent")
    assertThat(matching(condition(Category, Matches, string("^r")))).containsExactly("rent")
  }

  @Test
  fun `Category group conditions match the group`() {
    assertThat(matching(condition(CategoryGroup, Is, string("bills")))).containsExactly("rent")
    assertThat(matching(condition(CategoryGroup, Contains, string("spend"))))
      .containsExactly("food", "fuel")
  }

  @Test
  fun `Conditions on other fields are ignored`() {
    assertThat(matching(condition(Payee, Is, string("shop"))))
      .containsExactly("food", "fuel", "rent")
  }

  @Test
  fun `Any unreadable category condition turns filtering off`() {
    val conditions =
      listOf(condition(Category, Is, string("food")), condition(Category, Is, JsonPrimitive(1)))
    assertThat(matching(*conditions.toTypedArray())).containsExactly("food", "fuel", "rent")
  }

  @Test
  fun `Unknown operators match nothing, unless on another field`() {
    val unknown = Operator.Unknown("hasFoo")
    assertThat(matching(condition(Category, unknown, string("food")))).isEmpty()
    assertThat(matching(condition(Payee, unknown, string("shop"))))
      .containsExactly("food", "fuel", "rent")
  }

  @Test
  fun `Saved filter references are ignored`() {
    val saved = condition(Category, Is, string("food")).copy(customName = "Saved")
    assertThat(matching(saved)).containsExactly("food", "fuel", "rent")
  }

  @Test
  fun `Or keeps rows matching any condition`() {
    val conditions =
      listOf(condition(Category, Is, string("food")), condition(Category, Is, string("rent")))
    assertThat(budgetAmounts(ROWS, conditions, Or).map { it.category?.value })
      .containsExactly("food", "rent")
  }

  @Test
  fun `Bad patterns match nothing and long ones match everything`() {
    assertThat(matching(condition(Category, Matches, string("(")))).isEmpty()
    assertThat(matching(condition(Category, Matches, string("x".repeat(257)))))
      .containsExactly("food", "fuel", "rent")
  }

  @Test
  fun `Contains ignores case and accents`() {
    val filter = BudgetCategoryFilter(listOf(condition(Category, Contains, string("CAFE"))), And)
    assertThat(filter.matches(CategoryId("cafe"), "Café", null, null)).isTrue()
  }

  // Ported from upstream's
  // packages/desktop-client/src/components/reports/spreadsheets/budgetDataQuery.test.ts
  // (actualbudget/actual#9926)
  @Test
  fun `Contains reads wildcards and backslashes as plain text`() {
    val names = listOf("50% off", "500 off", "What?", "C:\\temp")
    fun matching(operator: Operator, value: String): List<String> {
      val filter = BudgetCategoryFilter(listOf(condition(Category, operator, string(value))), And)
      return names.filter { filter.matches(CategoryId(it), it, null, null) }
    }

    assertThat(matching(Contains, "50%")).containsExactly("50% off")
    assertThat(matching(Contains, "?")).containsExactly("What?")
    assertThat(matching(Contains, "\\")).containsExactly("C:\\temp")
    assertThat(matching(DoesNotContain, "50%")).containsExactly("500 off", "What?", "C:\\temp")
    assertThat(matching(DoesNotContain, "?")).containsExactly("50% off", "500 off", "C:\\temp")
  }

  @Test
  fun `Matches is case sensitive`() {
    assertThat(matching(condition(Category, Matches, string("^R")))).isEmpty()
  }

  @Test
  fun `Null IDs match only the uncategorised row`() {
    val filter = BudgetCategoryFilter(listOf(condition(Category, Is, JsonNull)), And)
    assertThat(filter.matches(null, null, null, null)).isTrue()
    assertThat(matching(condition(Category, Is, JsonNull))).isEmpty()
    assertThat(matching(condition(Category, OneOf, JsonArray(listOf(JsonNull, string("food"))))))
      .containsExactly("food")
  }

  @Test
  fun `Uncategorised rows have no name to contain anything`() {
    val contains = BudgetCategoryFilter(listOf(condition(Category, Contains, string("x"))), And)
    assertThat(contains.matches(null, null, null, null)).isFalse()
    val doesNotContain =
      BudgetCategoryFilter(listOf(condition(Category, DoesNotContain, string("x"))), And)
    assertThat(doesNotContain.matches(null, null, null, null)).isTrue()
  }

  @Test
  fun `Not one of an empty list matches nothing`() {
    assertThat(matching(condition(Category, NotOneOf, JsonArray(emptyList())))).isEmpty()
  }

  private fun matching(vararg conditions: Condition): List<String?> =
    budgetAmounts(ROWS, conditions.toList(), And).map { it.category?.value }

  private fun condition(field: Field, operator: Operator, value: JsonElement) =
    Condition(field = field, operator = operator, value = value)

  private fun string(value: String) = JsonPrimitive(value)

  private fun strings(vararg values: String) = JsonArray(values.map(::JsonPrimitive))

  private companion object {
    val ROWS =
      listOf(
        row("food", 100, group = "spending", groupName = "Spending"),
        row("fuel", 200, group = "spending", groupName = "Spending"),
        row("rent", 300, group = "bills", groupName = "Bills"),
      )

    fun row(
      category: String,
      amount: Long,
      group: String = "spending",
      groupName: String = "Spending",
    ) =
      CustomReportBudgets(
        interval_key = 202605,
        category = CategoryId(category),
        category_name = category,
        category_hidden = false,
        category_group = CategoryGroupId(group),
        category_group_name = groupName,
        category_group_hidden = false,
        amount = amount,
      )
  }
}

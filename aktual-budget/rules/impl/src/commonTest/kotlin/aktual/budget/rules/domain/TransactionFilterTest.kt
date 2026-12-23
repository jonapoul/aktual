package aktual.budget.rules.domain

import aktual.budget.model.AccountGroupId
import aktual.budget.model.AccountId
import aktual.budget.model.Amount
import aktual.budget.model.CategoryGroupId
import aktual.budget.model.CategoryId
import aktual.budget.model.Condition
import aktual.budget.model.ConditionOp
import aktual.budget.model.ConditionOptions
import aktual.budget.model.Field
import aktual.budget.model.Operator
import aktual.budget.model.PayeeId
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import kotlin.test.Test
import kotlinx.datetime.LocalDate

class TransactionFilterTest {
  @Test
  fun `No conditions match everything`() {
    val filter = filter()
    assertThat(filter.isEmpty).isTrue()
    assertThat(filter.matches(row())).isTrue()
  }

  @Test
  fun `Saved filter references and invalid conditions are skipped`() {
    val saved = cond(Notes, Is, "x").copy(customName = "Saved")
    val invalid = cond(Date, GreaterThan, "2020-08")
    assertThat(filter(saved, invalid).isEmpty).isTrue()
  }

  @Test
  fun `Unknown operators match nothing, whatever the other conditions`() {
    val unknown = cond(Notes, Operator.Unknown("hasFoo"), "x")
    val food = cond(Notes, Contains, "food")
    for (filter in listOf(filter(unknown), filter(food, unknown), filter(food, unknown, op = Or))) {
      assertThat(filter.isEmpty).isFalse()
      assertThat(filter.matches(row(notes = "food x"))).isFalse()
      assertThat(filter.couldMatchOn(LocalDate.parse("2020-01-01"))).isFalse()
    }
  }

  @Test
  fun `All conditions match with and, any with or`() {
    val food = cond(Notes, Contains, "food")
    val big = cond(Field.Amount, LessThan, -1000)
    val row = row(notes = "food", amount = -500)

    assertThat(filter(food, big).matches(row)).isFalse()
    assertThat(filter(food, big, op = Or).matches(row)).isTrue()
  }

  @Test
  fun `Negative operators match missing values`() {
    val row = row(notes = null)
    assertThat(filter(cond(Notes, IsNot, "x")).matches(row)).isTrue()
    assertThat(filter(cond(Notes, DoesNotContain, "x")).matches(row)).isTrue()
    assertThat(filter(cond(ImportedPayee, NotOneOf, listOf("x"))).matches(row)).isTrue()
    assertThat(filter(cond(Payee, IsNot, "shop")).matches(row)).isTrue()
    assertThat(filter(cond(Payee, IsNot, null)).matches(row)).isFalse()
  }

  @Test
  fun `Empty text matches missing or empty values`() {
    val filter = filter(cond(Notes, Is, ""))
    assertThat(filter.matches(row(notes = null))).isTrue()
    assertThat(filter.matches(row(notes = ""))).isTrue()
    assertThat(filter.matches(row(notes = "x"))).isFalse()
  }

  @Test
  fun `Text is matched ignoring case and accents`() {
    assertThat(filter(cond(Notes, Contains, "CAFE")).matches(row(notes = "Café"))).isTrue()
    assertThat(filter(cond(Notes, Is, "CAFÉ")).matches(row(notes = "café"))).isTrue()
    assertThat(filter(cond(Notes, Contains, "strasse")).matches(row(notes = "Straße"))).isTrue()
  }

  // Ported from upstream's packages/loot-core/src/server/transactions/transaction-rules.test.ts
  // and packages/loot-core/src/server/forecast/forecast-filters.test.ts (actualbudget/actual#9926)
  @Test
  fun `Contains reads wildcards and backslashes as plain text`() {
    val notes =
      listOf(
        "50% off",
        "500 off",
        "what?",
        "whats",
        "a?c",
        "abc",
        "c:\\temp",
        "c:temp",
        "\\$5 fee",
        "$5 fee",
        "a\\:b",
        "a:b",
        "first line\n50% off? c:\\temp",
      )
    val values = listOf("50%", "%", "?", "what?", "a?c", "\\", "\\t", "c:\\", "\\$", "\\:")
    for (value in values) {
      val contains = filter(cond(Notes, Contains, value))
      val doesNotContain = filter(cond(Notes, DoesNotContain, value))
      assertThat(notes.filter { contains.matches(row(notes = it)) }, value)
        .isEqualTo(notes.filter { value in it })
      assertThat(notes.filter { doesNotContain.matches(row(notes = it)) }, value)
        .isEqualTo(notes.filter { value !in it })
    }
  }

  @Test
  fun `Contains on a payee reads wildcards in the name as plain text`() {
    val filter = filter(cond(Payee, Contains, "50%"))
    assertThat(filter.matches(row(payee = "p1", payeeName = "50% club"))).isTrue()
    assertThat(filter.matches(row(payee = "p2", payeeName = "500 club"))).isFalse()
  }

  @Test
  fun `Text operators on ids match the name`() {
    val row = row(payee = "p1", payeeName = "Corner Shop", accountName = "Checking")
    assertThat(filter(cond(Payee, Contains, "shop")).matches(row)).isTrue()
    assertThat(filter(cond(Payee, Matches, "op$")).matches(row)).isTrue()
    // Unlike text fields, names aren't lowercased before a regex is matched
    assertThat(filter(cond(Payee, Matches, "^corner")).matches(row)).isFalse()
    assertThat(filter(cond(Account, DoesNotContain, "check")).matches(row)).isFalse()
    assertThat(filter(cond(Payee, Is, "p1")).matches(row)).isTrue()
  }

  // Ported from upstream's packages/loot-core/src/server/transactions/transaction-rules.test.ts
  // (actualbudget/actual#9766)
  @Test
  fun `Account groups match by id, and by name for text operators`() {
    val saver = row(accountGroup = "savings", accountGroupName = "Savings")
    val amex = row(accountGroup = "cards", accountGroupName = "Cards")
    val loose = row()
    val rows = listOf(saver, amex, loose)
    fun matching(condition: Condition) = rows.filter(filter(condition)::matches)

    assertThat(matching(cond(AccountGroup, Is, "savings"))).containsExactly(saver)
    assertThat(matching(cond(AccountGroup, IsNot, "savings"))).containsExactly(amex, loose)
    assertThat(matching(cond(AccountGroup, OneOf, listOf("savings", "cards"))))
      .containsExactly(saver, amex)
    assertThat(matching(cond(AccountGroup, NotOneOf, listOf("cards"))))
      .containsExactly(saver, loose)
    assertThat(matching(cond(AccountGroup, Contains, "sav"))).containsExactly(saver)
  }

  @Test
  fun `Empty lists match nothing`() {
    assertThat(filter(cond(Payee, OneOf, emptyList<String>())).matches(row())).isFalse()
    assertThat(filter(cond(Payee, NotOneOf, emptyList<String>())).matches(row())).isFalse()
  }

  @Test
  fun `Uncategorised leaves out transfers and split parents`() {
    val filter = filter(cond(Category, Is, null))
    assertThat(filter.matches(row())).isTrue()
    assertThat(filter.matches(row(isTransfer = true))).isFalse()
    assertThat(filter.matches(row(isParent = true))).isFalse()
  }

  @Test
  fun `Categorised leaves out split parents`() {
    val filter = filter(cond(Category, IsNot, null))
    assertThat(filter.matches(row(category = "food"))).isTrue()
    assertThat(filter.matches(row(category = "food", isParent = true))).isFalse()
    assertThat(filter.matches(row())).isFalse()
  }

  @Test
  fun `Transfer and parent flags`() {
    assertThat(filter(cond(Transfer, Is, true)).matches(row(isTransfer = true))).isTrue()
    assertThat(filter(cond(Transfer, Is, false)).matches(row(isTransfer = true))).isFalse()
    assertThat(filter(cond(Parent, Is, false)).matches(row())).isTrue()
  }

  @Test
  fun `On and off budget accounts`() {
    assertThat(filter(cond(Account, OffBudget, null)).matches(row(offBudget = true))).isTrue()
    assertThat(filter(cond(Account, OnBudget, null)).matches(row(offBudget = true))).isFalse()
  }

  @Test
  fun `Outflows are compared as positive amounts`() {
    val outflow = filter(cond(Field.Amount, GreaterThan, 500, ConditionOptions(outflow = true)))
    assertThat(outflow.matches(row(amount = -1000))).isTrue()
    assertThat(outflow.matches(row(amount = 1000))).isFalse()

    val inflow = filter(cond(Field.Amount, GreaterThan, 500, ConditionOptions(inflow = true)))
    assertThat(inflow.matches(row(amount = 1000))).isTrue()
    assertThat(inflow.matches(row(amount = -1000))).isFalse()
  }

  @Test
  fun `Amount ranges respect inflow and outflow`() {
    val range = mapOf("num1" to 1000, "num2" to 2000)
    val outflow = filter(cond(Field.Amount, IsBetween, range, ConditionOptions(outflow = true)))
    assertThat(outflow.matches(row(amount = -1500))).isTrue()
    assertThat(outflow.matches(row(amount = 1500))).isFalse()
    assertThat(outflow.matches(row(amount = -2500))).isFalse()

    val inflow = filter(cond(Field.Amount, IsBetween, range, ConditionOptions(inflow = true)))
    assertThat(inflow.matches(row(amount = 1500))).isTrue()
    assertThat(inflow.matches(row(amount = -1500))).isFalse()

    val either = filter(cond(Field.Amount, IsBetween, range))
    assertThat(either.matches(row(amount = 1500))).isTrue()
    assertThat(either.matches(row(amount = -1500))).isFalse()
  }

  @Test
  fun `Amount ranges from zero keep zero amounts in both directions`() {
    val range = mapOf("num1" to 0, "num2" to 100)
    val outflow = filter(cond(Field.Amount, IsBetween, range, ConditionOptions(outflow = true)))
    val inflow = filter(cond(Field.Amount, IsBetween, range, ConditionOptions(inflow = true)))
    assertThat(outflow.matches(row(amount = 0))).isTrue()
    assertThat(inflow.matches(row(amount = 0))).isTrue()
  }

  @Test
  fun `Tags match whole tags only`() {
    val filter = filter(cond(Notes, HasTags, "#food"))
    assertThat(filter.matches(row(notes = "lunch #food"))).isTrue()
    assertThat(filter.matches(row(notes = "lunch #foodie"))).isFalse()
    assertThat(filter.matches(row(notes = "lunch ##food"))).isFalse()
    assertThat(filter(cond(Notes, HasTags, "#")).matches(row(notes = "#food"))).isFalse()
  }

  // Ported from upstream's packages/loot-core/src/server/transactions/transaction-rules.test.ts
  // (actualbudget/actual#10031). Unlike in rules, case matters
  @Test
  fun `None of tags matches missing notes and other tags`() {
    val filter = filter(cond(Notes, HasNoneOfTags, "#Tag_1 #Tag_2"))
    val notes = listOf("a #Tag_1", "#Tag_2 b", "plain", null, "##Tag_1", "#Tag_10", "#tag_1")
    assertThat(notes.filter { filter.matches(row(notes = it)) })
      .containsExactly("plain", null, "##Tag_1", "#Tag_10", "#tag_1")
  }

  @Test
  fun `None of tags matches nothing without any tags`() {
    val filter = filter(cond(Notes, HasNoneOfTags, "#"))
    assertThat(filter.matches(row(notes = "plain"))).isFalse()
    assertThat(filter.couldMatchOn(LocalDate.parse("2020-01-01"))).isFalse()
  }

  // Ported from upstream's
  // packages/loot-core/src/server/transactions/split-parent-note-filter.test.ts
  // (actualbudget/actual#10031)
  @Test
  fun `None of tags leaves out split parents for notes only`() {
    assertThat(filter(cond(Notes, HasNoneOfTags, "#work")).matches(row(isParent = true))).isFalse()
    assertThat(filter(cond(PayeeName, HasNoneOfTags, "#work")).matches(row(isParent = true)))
      .isTrue()
  }

  // Ported from upstream's
  // packages/loot-core/src/server/transactions/split-parent-note-filter.test.ts
  // (actualbudget/actual#9836)
  @Test
  fun `Split children match their parent's notes`() {
    val child = row(notes = "mine #own", parentNotes = "kro #tag")
    listOf(
        cond(Notes, Is, "kro #tag"),
        cond(Notes, Is, "mine #own"),
        cond(Notes, Contains, "kro"),
        cond(Notes, Matches, "^kro"),
        cond(Notes, HasTags, "#tag"),
        cond(Notes, HasTags, "#tag #own"),
        cond(Notes, HasAnyTag, "#tag #other"),
        cond(Notes, DoesNotContain, "other"),
        cond(Notes, HasNoneOfTags, "#other"),
      )
      .forEach { assertThat(filter(it).matches(child), it.toString()).isTrue() }
    listOf(
        cond(Notes, HasTags, "#tag #other"),
        cond(Notes, DoesNotContain, "kro"),
        cond(Notes, DoesNotContain, "mine"),
        cond(Notes, HasNoneOfTags, "#tag"),
        cond(Notes, HasNoneOfTags, "#own"),
      )
      .forEach { assertThat(filter(it).matches(child), it.toString()).isFalse() }
  }

  @Test
  fun `Only a split child's own notes count when looking for empty or unequal notes`() {
    assertThat(filter(cond(Notes, Is, "")).matches(row(notes = "x", parentNotes = ""))).isFalse()
    val child = row(notes = "mine", parentNotes = "kro")
    assertThat(filter(cond(Notes, IsNot, "kro")).matches(child)).isTrue()
  }

  @Test
  fun `None of tags on a payee name is case-sensitive`() {
    val filter = filter(cond(PayeeName, HasNoneOfTags, "#online"))
    assertThat(filter.matches(row(payeeName = "Corner shop"))).isTrue()
    assertThat(filter.matches(row(payeeName = "Shop #ONLINE"))).isTrue()
    assertThat(filter.matches(row(payeeName = "Shop #online"))).isFalse()
  }

  @Test
  fun `Dates compare by day`() {
    val row = row(date = "2020-08-10")
    assertThat(filter(cond(Date, GreaterThan, "2020-08-09")).matches(row)).isTrue()
    assertThat(filter(cond(Date, LessThanOrEquals, "2020-08-09")).matches(row)).isFalse()
    assertThat(filter(cond(Date, Is, "2020-08")).matches(row)).isTrue()
  }

  @Test
  fun `Dates between two days include both ends`() {
    val filter =
      filter(cond(Date, IsBetween, mapOf("num1" to "2020-08-10", "num2" to "2020-08-05")))
    assertThat(filter.matches(row(date = "2020-08-04"))).isFalse()
    assertThat(filter.matches(row(date = "2020-08-05"))).isTrue()
    assertThat(filter.matches(row(date = "2020-08-10"))).isTrue()
    assertThat(filter.matches(row(date = "2020-08-11"))).isFalse()
  }

  @Test
  fun `Invalid regex matches nothing`() {
    assertThat(filter(cond(Notes, Matches, "(")).matches(row(notes = "("))).isFalse()
  }

  @Test
  fun `Bounds narrow by every condition together`() {
    val filter =
      filter(
        cond(Account, OneOf, listOf("a", "b")),
        cond(Account, Is, "b"),
        cond(Category, Is, "food"),
        cond(Date, GreaterThanOrEquals, "2020-01-01"),
        cond(Date, LessThan, "2020-02-01"),
        cond(Notes, Contains, "x"),
      )
    assertThat(filter.bounds)
      .isEqualTo(
        FilterBounds(
          from = LocalDate.parse("2020-01-01"),
          to = LocalDate.parse("2020-02-01"),
          accounts = setOf("b"),
          categories = setOf("food"),
        ),
      )
  }

  @Test
  fun `Bounds narrow by a date range`() {
    val filter =
      filter(
        cond(Date, IsBetween, mapOf("num1" to "2020-03-01", "num2" to "2020-01-01")),
        cond(Date, LessThan, "2020-02-01"),
      )
    assertThat(filter.bounds)
      .isEqualTo(
        FilterBounds(from = LocalDate.parse("2020-01-01"), to = LocalDate.parse("2020-02-01")),
      )
  }

  @Test
  fun `Bounds don't narrow by any one of several conditions`() {
    val filter = filter(cond(Payee, Is, "a"), cond(Payee, Is, "b"), op = Or)
    assertThat(filter.bounds).isEqualTo(FilterBounds())
  }

  @Test
  fun `Bounds skip conditions they can't express`() {
    val filter =
      filter(
        cond(Category, Is, null),
        cond(Payee, OneOf, listOf("a", null)),
        cond(Account, IsNot, "a"),
        cond(Date, Is, "2020-08"),
      )
    assertThat(filter.bounds).isEqualTo(FilterBounds())
  }

  private fun filter(vararg conditions: Condition, op: ConditionOp = And) =
    CompiledTransactionFilter.compile(conditions.toList(), op)

  private fun row(
    date: String = "2020-01-01",
    amount: Long = 0,
    payee: String? = null,
    payeeName: String? = null,
    accountName: String? = null,
    offBudget: Boolean = false,
    accountGroup: String? = null,
    accountGroupName: String? = null,
    category: String? = null,
    notes: String? = null,
    parentNotes: String? = null,
    isTransfer: Boolean = false,
    isParent: Boolean = false,
  ) =
    FilterRow(
      date = LocalDate.parse(date),
      amount = Amount(amount),
      account = AccountId("account"),
      accountName = accountName,
      offBudget = offBudget,
      accountGroup = accountGroup?.let(::AccountGroupId),
      accountGroupName = accountGroupName,
      payee = payee?.let(::PayeeId),
      payeeName = payeeName,
      category = category?.let(::CategoryId),
      categoryGroup = category?.let { CategoryGroupId("group") },
      notes = notes,
      parentNotes = parentNotes,
      isTransfer = isTransfer,
      isParent = isParent,
    )
}

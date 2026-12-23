package aktual.budget.reports.vm

import aktual.budget.model.Amount
import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.containsExactly
import assertk.assertions.containsExactlyInAnyOrder
import assertk.assertions.each
import assertk.assertions.extracting
import assertk.assertions.hasSize
import assertk.assertions.isCloseTo
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.single
import kotlin.test.Test
import kotlinx.datetime.Month.JANUARY
import kotlinx.datetime.YearMonth

class SankeyTest {
  @Test
  fun `Income flows from payee through category and account into expense categories`() {
    val data =
      calculate(
        income(total = 1000, payeeId = "employer", payeeName = "Employer"),
        expense(total = -300, categoryId = "food", category = "Food"),
      )

    assertThat(data.nodes)
      .extracting(SankeyNode::key, SankeyNode::column)
      .containsExactlyInAnyOrder(
        "employer" to 0,
        "salary" to 1,
        "checking" to 2,
        "bills" to 3,
        "food" to 4,
      )
    assertThat(data.flows())
      .containsExactlyInAnyOrder(
        Flow("employer", "salary", 1000),
        Flow("salary", "checking", 1000),
        Flow("checking", "bills", 300),
        Flow("bills", "food", 300),
      )
    assertThat(data.node("checking").value).isEqualTo(Amount(1000))
  }

  @Test
  fun `Refunded expense category flows from its payee into the account`() {
    val data =
      calculate(
        expense(
          total = 25,
          categoryId = "food",
          category = "Food",
          payeeId = "store",
          payee = "Store",
        ),
      )

    assertThat(data.flows())
      .containsExactlyInAnyOrder(
        Flow("store", "food__NEGATIVE", 25),
        Flow("food__NEGATIVE", "checking", 25),
      )
    assertThat(data.node("food__NEGATIVE").label).isEqualTo(SankeyLabel.Text("Food"))
    assertThat(data.node("store").label).isEqualTo(SankeyLabel.Text("Store"))
  }

  @Test
  fun `Refunds without a payee are included in the category value`() {
    val data =
      calculate(
        expense(total = 50, categoryId = "food", payeeId = "store", payee = "Store"),
        expense(total = 50, categoryId = "food"),
      )

    assertThat(data.flows())
      .containsExactlyInAnyOrder(
        Flow("store", "food__NEGATIVE", 50),
        Flow("food__NO_PAYEE", "food__NEGATIVE", 50),
        Flow("food__NEGATIVE", "checking", 100),
      )
    assertThat(data.node("food__NO_PAYEE").label).isEqualTo(NoPayee)
    assertThat(data.node("food__NEGATIVE").value).isEqualTo(Amount(100))
  }

  // Ported from upstream's
  // packages/desktop-client/src/components/reports/spreadsheets/sankey-spreadsheet.test.ts
  // (actualbudget/actual#9991)
  @Test
  fun `Income without a payee flows from a no payee node`() {
    val data = calculate(income(total = 1000))

    assertThat(data.flows())
      .containsExactlyInAnyOrder(
        Flow("salary__NO_PAYEE", "salary", 1000),
        Flow("salary", "checking", 1000),
      )
    assertThat(data.node("salary__NO_PAYEE").label).isEqualTo(NoPayee)
  }

  @Test
  fun `Negative income flows out of the account and is coloured as negative`() {
    val data = calculate(income(total = -100))

    assertThat(data.flows()).containsExactly(Flow("checking", "salary__NEGATIVE", 100))
    assertThat(data.node("salary__NEGATIVE").color).isEqualTo(Negative)
    assertThat(data.links.single().color).isEqualTo(Negative)
  }

  @Test
  fun `Grouped accounts merge into one income node`() {
    val data =
      calculate(
        income(total = 1000, accountId = "a1"),
        income(total = 500, accountId = "a2"),
        params = SankeyParams(groupAccounts = true),
      )

    val account = data.node("all_income")
    assertThat(account.label).isEqualTo(Income)
    assertThat(account.value).isEqualTo(Amount(1500))
    assertThat(account.color).isEqualTo(Primary)
  }

  @Test
  fun `Grouped accounts net a category's payments and deposits across accounts`() {
    val data =
      calculate(
        expense(total = -100, categoryId = "food", accountId = "a1"),
        expense(total = 25, categoryId = "food", accountId = "a2"),
        params = SankeyParams(groupAccounts = true),
      )

    assertThat(data.flows())
      .containsExactlyInAnyOrder(
        Flow("all_income", "bills", 75),
        Flow("bills", "food", 75),
      )
  }

  @Test
  fun `Grouped accounts net a category's deposits and payments across accounts`() {
    val data =
      calculate(
        expense(total = -25, categoryId = "food", accountId = "a1"),
        expense(total = 100, categoryId = "food", accountId = "a2"),
        params = SankeyParams(groupAccounts = true),
      )

    assertThat(data.flows())
      .containsExactlyInAnyOrder(
        Flow("food__NO_PAYEE", "food__NEGATIVE", 75),
        Flow("food__NEGATIVE", "all_income", 75),
      )
  }

  @Test
  fun `Grouped accounts drop categories that net to zero`() {
    val data =
      calculate(
        expense(total = -100, categoryId = "food", accountId = "a1"),
        expense(total = 100, categoryId = "food", accountId = "a2"),
        params = SankeyParams(groupAccounts = true),
      )

    assertThat(data.nodes).isEmpty()
  }

  @Test
  fun `Grouped accounts keep separate payees apart`() {
    val entries =
      aggregateAccounts(
        listOf(
          income(total = 100, accountId = "a1", payeeId = "one"),
          income(total = -25, accountId = "a2", payeeId = "one"),
          income(total = 50, accountId = "a2", payeeId = "two"),
        ),
      )

    assertThat(entries)
      .extracting(SankeyEntry::payeeId, SankeyEntry::accountId, SankeyEntry::total)
      .containsExactly(Triple("one", "all_income", 75L), Triple("two", "all_income", 50L))
  }

  @Test
  fun `Categories under the threshold are grouped into one Other node`() {
    val data =
      calculate(
        expense(total = -500, categoryId = "big"),
        expense(total = -100, categoryId = "small1", groupId = "g1"),
        expense(total = -50, categoryId = "small2", groupId = "g2"),
        params = SankeyParams(categoryPercentage = 20.0),
      )

    assertThat(data.categories()).containsExactly("big", "category__OTHER_BUCKET")
    assertThat(data.node("category__OTHER_BUCKET").label).isEqualTo(Other)
    assertThat(data.node("category__OTHER_BUCKET").value).isEqualTo(Amount(150))
  }

  @Test
  fun `A lone category under the threshold keeps its name`() {
    val data =
      calculate(
        expense(total = -500, categoryId = "big"),
        expense(total = -50, categoryId = "small"),
        params = SankeyParams(categoryPercentage = 20.0),
      )

    assertThat(data.categories()).containsExactly("big", "small")
  }

  @Test
  fun `No percentage grouping keeps every category`() {
    val entries =
      arrayOf(
        expense(total = -1000, categoryId = "big"),
        expense(total = -1, categoryId = "tiny1"),
        expense(total = -1, categoryId = "tiny2"),
      )

    assertThat(calculate(*entries).categories()).containsExactly("big", "category__OTHER_BUCKET")
    assertThat(
        calculate(*entries, params = SankeyParams(categoryPercentage = NO_SANKEY_GROUPING))
          .categories(),
      )
      .containsExactly("big", "tiny1", "tiny2")
  }

  @Test
  fun `Accounts are never grouped by percentage`() {
    val data =
      calculate(
        expense(total = -1000, categoryId = "a", accountId = "big"),
        expense(total = -1, categoryId = "b", accountId = "tiny1"),
        expense(total = -1, categoryId = "c", accountId = "tiny2"),
        params = SankeyParams(categoryPercentage = 20.0),
      )

    assertThat(data.nodes.filter { it.column == 0 }.map { it.key })
      .containsExactly("big", "tiny1", "tiny2")
  }

  @Test
  fun `Limiting nodes groups more categories into Other`() {
    val data =
      calculate(
        expense(total = -500, categoryId = "big"),
        expense(total = -200, categoryId = "medium"),
        expense(total = -100, categoryId = "small1"),
        expense(total = -50, categoryId = "small2"),
      )

    fun categories(maxNodes: Int) = data.limitTo(maxNodes).categories()

    assertThat(data.reduced).hasSize(2)
    assertThat(categories(maxNodes = 1)).containsExactly("big", "category__OTHER_BUCKET")
    assertThat(categories(maxNodes = 2)).containsExactly("big", "category__OTHER_BUCKET")
    assertThat(categories(maxNodes = 3)).containsExactly("big", "medium", "category__OTHER_BUCKET")
    assertThat(categories(maxNodes = 4)).containsExactly("big", "medium", "small1", "small2")
    assertThat(data.limitTo(maxNodes = 100)).isEqualTo(data)
  }

  @Test
  fun `Limiting nodes groups accounts into an Other node for their column`() {
    val data =
      calculate(
        expense(total = -500, categoryId = "a", accountId = "big"),
        expense(total = -200, categoryId = "a", accountId = "medium"),
        expense(total = -100, categoryId = "a", accountId = "small"),
      )

    assertThat(data.limitTo(maxNodes = 2).nodes.filter { it.column == 0 }.map { it.key })
      .containsExactly("big", "account-0__OTHER_BUCKET")
  }

  @Test
  fun `Links into Other nodes list the grouped categories, biggest first`() {
    val data =
      calculate(
        expense(total = -500, categoryId = "big", category = "Big"),
        expense(total = -50, categoryId = "small1", category = "Small 1"),
        expense(total = -100, categoryId = "small2", category = "Small 2"),
        params = SankeyParams(categoryPercentage = 20.0),
      )

    val link = data.links.single { data.nodes[it.target].key == "category__OTHER_BUCKET" }
    assertThat(link.grouped)
      .containsExactly(
        SankeyGroupedItem(SankeyLabel.Text("Small 2"), Amount(100)),
        SankeyGroupedItem(SankeyLabel.Text("Small 1"), Amount(50)),
      )
    assertThat(data.links.filter { data.nodes[it.target].key != "category__OTHER_BUCKET" }).each {
      it.transform { link -> link.grouped }.isEmpty()
    }
  }

  @Test
  fun `Grouped categories with the same name are summed`() {
    val data =
      calculate(
        expense(total = -500, categoryId = "big"),
        expense(total = -100, categoryId = "misc1", category = "Misc"),
        expense(total = -50, categoryId = "misc2", category = "Misc"),
        params = SankeyParams(categoryPercentage = 20.0),
      )

    val link = data.links.single { data.nodes[it.target].key == "category__OTHER_BUCKET" }
    assertThat(link.grouped)
      .containsExactly(SankeyGroupedItem(SankeyLabel.Text("Misc"), Amount(150)))
  }

  @Test
  fun `Other nodes go at the bottom of their column`() {
    val data =
      calculate(
        expense(total = -500, categoryId = "a"),
        expense(total = -120, categoryId = "d"),
        expense(total = -70, categoryId = "b"),
        expense(total = -60, categoryId = "c"),
        params = SankeyParams(categoryPercentage = 10.0, sort = Global),
      )

    assertThat(data.node("category__OTHER_BUCKET").value).isEqualTo(Amount(130))
    assertThat(data.categories()).containsExactly("a", "d", "category__OTHER_BUCKET")
  }

  @Test
  fun `Per group sorting keeps categories together under their group`() {
    val data =
      calculate(
        expense(total = -100, categoryId = "a1", groupId = "a"),
        expense(total = -500, categoryId = "b1", groupId = "b"),
        expense(total = -300, categoryId = "a2", groupId = "a"),
      )

    assertThat(data.nodes.filter { it.column == 1 }.map { it.key }).containsExactly("b", "a")
    assertThat(data.nodes.filter { it.column == 2 }.map { it.key })
      .containsExactly("b1", "a2", "a1")
  }

  @Test
  fun `Budget order sorting follows the given category order`() {
    val data =
      calculate(
        expense(total = -100, categoryId = "a1", groupId = "a"),
        expense(total = -400, categoryId = "b1", groupId = "b"),
        expense(total = -300, categoryId = "a2", groupId = "a"),
        params = SankeyParams(sort = BudgetOrder),
        categoryOrder = listOf("a", "a1", "a2", "b", "b1"),
      )

    assertThat(data.nodes.filter { it.column == 2 }.map { it.key })
      .containsExactly("a1", "a2", "b1")
  }

  @Test
  fun `Layer range drops layers outside it`() {
    val data =
      calculate(
        income(total = 1000, payeeId = "employer"),
        expense(total = -300, categoryId = "food"),
        params = SankeyParams(layerFrom = Account, layerTo = CategoryGroup),
      )

    assertThat(data.nodes)
      .extracting(SankeyNode::key, SankeyNode::column)
      .containsExactlyInAnyOrder("checking" to 0, "bills" to 1)
  }

  @Test
  fun `Percentages are relative to the column total`() {
    val data =
      calculate(
        expense(total = -300, categoryId = "a"),
        expense(total = -100, categoryId = "b"),
      )

    assertThat(data.node("a").percent.intValue).isEqualTo(75)
    assertThat(data.node("b").percent.intValue).isEqualTo(25)
  }

  @Test
  fun `Account percentages span every account column`() {
    val data =
      calculate(
        expense(total = -75, categoryId = "food", accountId = "a"),
        expense(total = -25, categoryId = "rent", accountId = "b"),
        transfers = listOf(SankeyTransferPair("a", "a", "b", "b", 25)),
      )

    // a sends 75 to bills and 25 to b, which sends 25 to bills
    assertThat(data.node("b").column).isEqualTo(data.node("a").column + 1)
    assertThat(data.node("a").percent.intValue).isEqualTo(80)
    assertThat(data.node("b").percent.intValue).isEqualTo(20)
  }

  // Ported from upstream's
  // packages/desktop-client/src/components/reports/spreadsheets/sankey-spreadsheet.test.ts
  // (actualbudget/actual#9991)
  @Test
  fun `Account percentages use the larger of the money in and out`() {
    val data =
      calculate(
        income(total = 1000, accountId = "checking"),
        income(total = 2, accountId = "card"),
        expense(total = -20, categoryId = "food", accountId = "checking"),
        expense(total = -20, categoryId = "food", accountId = "card"),
      )

    // 1000 and 20 of 1020
    assertThat(data.node("checking").percent.doubleValue).isCloseTo(98.0, delta = 0.05)
    assertThat(data.node("card").percent.doubleValue).isCloseTo(2.0, delta = 0.05)
  }

  @Test
  fun `Transfers push the receiving account into a later column`() {
    val data =
      calculate(
        income(total = 1000, accountId = "checking"),
        expense(total = -300, categoryId = "food", accountId = "savings"),
        transfers =
          aggregateTransferPairs(
            listOf(
              SankeyTransfer("t1", "t2", -400, "checking", "Checking"),
              SankeyTransfer("t2", "t1", 400, "savings", "Savings"),
            ),
          ),
      )

    assertThat(data.flows()).contains(Flow("checking", "savings", 400))
    assertThat(data.node("checking").column).isEqualTo(2)
    assertThat(data.node("savings").column).isEqualTo(3)
    assertThat(data.node("bills").column).isEqualTo(4)
  }

  @Test
  fun `Transfer pairs net out between two accounts`() {
    val pairs =
      aggregateTransferPairs(
        listOf(
          SankeyTransfer("t1", "t2", -400, "a", "A"),
          SankeyTransfer("t2", "t1", 400, "b", "B"),
          SankeyTransfer("t3", "t4", 100, "a", "A"),
          SankeyTransfer("t4", "t3", -100, "b", "B"),
        ),
      )

    assertThat(pairs).single().isEqualTo(SankeyTransferPair("a", "A", "b", "B", 300))
  }

  @Test
  fun `Equal transfers round three accounts cancel out`() {
    val pairs =
      aggregateTransferPairs(
        transfers("a" to "b" to 100, "b" to "c" to 100, "c" to "a" to 100),
      )

    assertThat(pairs).isEmpty()
    assertThat(calculate(transfers = pairs).nodes).isEmpty()
  }

  @Test
  fun `Unequal transfers round three accounts cancel the smallest`() {
    val pairs =
      aggregateTransferPairs(transfers("a" to "b" to 100, "b" to "c" to 100, "c" to "a" to 40))

    assertThat(pairs)
      .containsExactly(
        SankeyTransferPair("a", "A", "b", "B", 60),
        SankeyTransferPair("b", "B", "c", "C", 60),
      )
  }

  @Test
  fun `Overlapping transfer cycles cancel in account order`() {
    val pairs =
      aggregateTransferPairs(
        transfers(
          "a" to "b" to 100,
          "b" to "c" to 100,
          "c" to "a" to 100,
          "b" to "d" to 50,
          "d" to "a" to 50,
        ),
      )

    assertThat(pairs)
      .containsExactly(
        SankeyTransferPair("b", "B", "d", "D", 50),
        SankeyTransferPair("d", "D", "a", "A", 50),
      )
  }

  @Test
  fun `No transactions gives no nodes`() {
    assertThat(calculate().nodes).isEmpty()
  }

  // Each flow becomes a transfer out of one account and the matching one into the other
  private fun transfers(vararg flows: Pair<Pair<String, String>, Long>) =
    flows.flatMap { [accounts, amount] ->
      val [from, to] = accounts
      listOf(
        SankeyTransfer("$from-$to", "$to-$from", -amount, from, from.uppercase()),
        SankeyTransfer("$to-$from", "$from-$to", amount, to, to.uppercase()),
      )
    }

  private data class Flow(val from: String, val to: String, val value: Long)

  private fun SankeyData.flows() = links.map { link ->
    Flow(nodes[link.source].key, nodes[link.target].key, link.value.toLong())
  }

  private fun SankeyData.node(key: String) = nodes.first { it.key == key }

  private fun SankeyData.categories() = nodes.filter { it.column == 2 }.map { it.key }

  private fun calculate(
    vararg entries: SankeyEntry,
    transfers: List<SankeyTransferPair> = emptyList(),
    categoryOrder: List<String> = emptyList(),
    params: SankeyParams = SankeyParams(),
  ) =
    calculateSankey(
      title = null,
      start = MONTH,
      end = MONTH,
      entries = entries.toList(),
      transfers = transfers,
      categoryOrder = categoryOrder,
      params = params,
    )

  private fun income(
    total: Long,
    accountId: String = "checking",
    payeeId: String? = null,
    payeeName: String? = null,
  ) =
    SankeyEntry(
      categoryGroupId = "income",
      categoryGroup = "Income",
      categoryId = "salary",
      category = "Salary",
      isIncome = true,
      total = total,
      accountId = accountId,
      accountName = accountId,
      payeeId = payeeId,
      payeeName = payeeName,
    )

  private fun expense(
    total: Long,
    categoryId: String,
    category: String = categoryId,
    groupId: String = "bills",
    accountId: String = "checking",
    payeeId: String? = null,
    payee: String? = null,
  ) =
    SankeyEntry(
      categoryGroupId = groupId,
      categoryGroup = groupId,
      categoryId = categoryId,
      category = category,
      isIncome = false,
      total = total,
      accountId = accountId,
      accountName = accountId,
      payeeId = payeeId,
      payeeName = payee,
    )

  private companion object {
    val MONTH = YearMonth(2024, JANUARY)
  }
}

package aktual.budget.reports.vm

import aktual.budget.model.Amount
import aktual.budget.reports.vm.SankeyColor.Palette
import aktual.core.model.Percent
import kotlin.math.abs
import kotlin.math.max
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.YearMonth
import kotlinx.datetime.minusMonth
import kotlinx.datetime.plusMonth

private const val OTHER_SUFFIX = "__OTHER_BUCKET"
private const val NEGATIVE_SUFFIX = "__NEGATIVE"
private const val NO_PAYEE_SUFFIX = "__NO_PAYEE"
private const val ALL_ACCOUNTS = "all_income"
private const val TO_BUDGET = "to_budget"
private const val BUDGETED = "budgeted"
private const val LAST_MONTH_OVERSPENT = "last_month_overspent"
private const val FOR_NEXT_MONTH = "for_next_month"
private const val FROM_PREVIOUS_MONTH = "from_previous_month"
private const val AVAILABLE_INCOME = "available_income"

// Never grouped into "Other"
private val STRUCTURAL_KEYS =
  setOf(
    ALL_ACCOUNTS,
    TO_BUDGET,
    BUDGETED,
    LAST_MONTH_OVERSPENT,
    FOR_NEXT_MONTH,
    FROM_PREVIOUS_MONTH,
    AVAILABLE_INCOME,
  )
private const val PALETTE_SIZE = 9
private const val HEX_RADIX = 16
private const val COLOR_KEY_CHARS = 3

// Declared in the order they're drawn from left to right
enum class SankeyLayer(val key: String) {
  IncomePayee("payee"),
  IncomeCategory("income_category"),
  Account("account"),
  Budget("budget"),
  CategoryGroup("category_group"),
  Category("category");

  companion object {
    fun parse(key: String?): SankeyLayer? = entries.firstOrNull { it.key == key }
  }
}

internal data class SankeyEntry(
  val categoryGroupId: String,
  val categoryGroup: String,
  val categoryId: String,
  val category: String,
  val isIncome: Boolean,
  // Signed sum of the transactions
  val total: Long,
  val accountId: String,
  val accountName: String,
  val payeeId: String? = null,
  val payeeName: String? = null,
)

internal value class SankeyTransfer(
  val id: String,
  val transferId: String,
  val amount: Long,
  val accountId: String,
  val accountName: String,
)

internal value class SankeyTransferPair(
  val fromAccountId: String,
  val fromAccountName: String,
  val toAccountId: String,
  val toAccountName: String,
  val amount: Long,
)

// One budget category's total over the range: what an income category received, or what an expense
// category had budgeted
internal data class SankeyBudgetEntry(
  val categoryGroupId: String,
  val categoryGroup: String,
  val categoryId: String,
  val category: String,
  val isIncome: Boolean,
  val value: Long,
)

// packages/desktop-client/src/components/reports/spreadsheets/sankey-spreadsheet.ts
// createBudgetSpreadsheet()
internal value class SankeyBudget(
  val entries: List<SankeyBudgetEntry>,
  // From the last month
  val toBudget: Long,
  // Carried into the first month
  val fromPreviousMonth: Long,
  val lastMonthOverspent: Long,
  val forNextMonth: Long,
)

internal value class SankeyParams(
  // Nodes under this share of their column group into "Other"
  val categoryPercentage: Double = DEFAULT_SANKEY_GROUPING,
  val sort: CategorySort = PerGroup,
  val layerFrom: SankeyLayer = IncomePayee,
  val layerTo: SankeyLayer = Category,
  val groupAccounts: Boolean = false,
  val showPercentages: Boolean = false,
)

private data class GraphNode(
  val layer: SankeyLayer,
  val label: SankeyLabel,
  val isNegative: Boolean = false,
  val to: LinkedHashMap<String, Long> = LinkedHashMap(),
)

private typealias Graph = LinkedHashMap<String, GraphNode>

// Labels and values of the nodes merged into each link, keyed by the link's source and target
private typealias GroupedItems = HashMap<Pair<String, String>, LinkedHashMap<SankeyLabel, Long>>

// packages/desktop-client/src/components/reports/spreadsheets/sankey-spreadsheet.ts
// createTransactionsGraph() and buildSankeyData()
// categoryOrder lists category group and category IDs in budget order, for CategorySort.BudgetOrder
internal fun calculateSankey(
  title: String?,
  start: YearMonth,
  end: YearMonth,
  entries: List<SankeyEntry>,
  transfers: List<SankeyTransferPair>,
  categoryOrder: List<String>,
  params: SankeyParams,
): SankeyData =
  sankeyData(title, start, end, categoryOrder, params) {
    val netted = if (params.groupAccounts) aggregateAccounts(entries) else entries
    transactionsGraph(netted, transfers, params.groupAccounts)
  }

// createBudgetGraph() and buildSankeyData()
internal fun calculateBudgetSankey(
  title: String?,
  start: YearMonth,
  end: YearMonth,
  budget: SankeyBudget,
  categoryOrder: List<String>,
  params: SankeyParams,
): SankeyData =
  sankeyData(title, start, end, categoryOrder, params) { budgetGraph(budget, start, end) }

private fun sankeyData(
  title: String?,
  start: YearMonth,
  end: YearMonth,
  categoryOrder: List<String>,
  params: SankeyParams,
  baseGraph: () -> Graph,
): SankeyData {
  fun graph(maxNodes: Int?) = sankeyGraph(baseGraph(), categoryOrder, params, maxNodes)
  val full = graph(maxNodes = null)
  val tallest = full.nodes.groupingBy { it.column }.eachCount().values.maxOrNull() ?: 0

  // Stops at the first limit that groups nothing, since every larger one gives the same graph
  val reduced = mutableListOf<SankeyGraph>()
  for (maxNodes in MIN_SANKEY_NODES until tallest) {
    val smaller = graph(maxNodes)
    if (smaller == full) break
    reduced += smaller
  }

  return SankeyData(
    title = title,
    start = start,
    end = end,
    showPercentages = params.showPercentages,
    nodes = full.nodes,
    links = full.links,
    reduced = reduced.toImmutableList(),
  )
}

private fun sankeyGraph(
  graph: Graph,
  categoryOrder: List<String>,
  params: SankeyParams,
  maxNodes: Int?,
): SankeyGraph {
  val grouped = GroupedItems()
  groupByPercentage(graph, params.categoryPercentage, grouped)
  if (maxNodes != null) groupToFit(graph, maxNodes, params.layerFrom, params.layerTo, grouped)
  val sorted = sortGraph(graph, params.sort, categoryOrder)
  filterLayers(sorted, params.layerFrom, params.layerTo)
  cleanUpNodes(sorted)
  return toSankeyGraph(sorted, grouped)
}

// Merges transfers into net flows between accounts. Money going round a loop of accounts (A to B
// to C to A) cancels out, so the accounts never feed into each other
internal fun aggregateTransferPairs(transfers: List<SankeyTransfer>): List<SankeyTransferPair> {
  val byId = transfers.associateBy { it.id }
  val names = transfers.associate { it.accountId to it.accountName }
  val graph = TransferGraph()

  for (from in transfers) {
    val to = byId[from.transferId]
    if (to == null || from.accountId >= to.accountId || from.amount == 0L) continue
    val [source, target] =
      if (from.amount < 0) from.accountId to to.accountId else to.accountId to from.accountId
    val children = graph.getOrPut(source, ::LinkedHashMap)
    children[target] = (children[target] ?: 0L) + abs(from.amount)
  }

  graph.cancelCycles()

  return graph
    .flatMap { [fromId, children] ->
      children.map { [toId, amount] ->
        SankeyTransferPair(
          fromAccountId = fromId,
          fromAccountName = names[fromId].orEmpty(),
          toAccountId = toId,
          toAccountName = names[toId].orEmpty(),
          amount = amount,
        )
      }
    }
    .sortedWith(compareBy({ it.fromAccountId }, { it.toAccountId }))
}

// Amount sent from each account to each other one
private typealias TransferGraph = LinkedHashMap<String, LinkedHashMap<String, Long>>

private fun TransferGraph.cancelCycles() {
  while (true) {
    val cycle = findCycle() ?: return
    val amount = cycle.minOf { [from, to] -> getValue(from).getValue(to) }
    for ([from, to] in cycle) {
      val children = getValue(from)
      val remaining = children.getValue(to) - amount
      if (remaining > 0) children[to] = remaining else children.remove(to)
      if (children.isEmpty()) remove(from)
    }
  }
}

// Searches depth-first in key order, so the same transfers always cancel the same way
private fun TransferGraph.findCycle(): List<Pair<String, String>>? {
  val visited = HashSet<String>()
  val path = mutableListOf<String>()

  fun visit(key: String): List<Pair<String, String>>? {
    val index = path.indexOf(key)
    if (index >= 0) return (path.subList(index, path.size) + key).zipWithNext()
    if (!visited.add(key)) return null
    path += key
    for (child in get(key)?.keys.orEmpty().sorted()) {
      visit(child)?.let {
        return it
      }
    }
    path.removeAt(path.lastIndex)
    return null
  }

  return keys.sorted().firstNotNullOfOrNull(::visit)
}

private fun transactionsGraph(
  entries: List<SankeyEntry>,
  transfers: List<SankeyTransferPair>,
  groupAccounts: Boolean,
): Graph {
  val graph = Graph()

  fun addAccount(id: String, name: String) {
    val accountId = if (groupAccounts) ALL_ACCOUNTS else id
    val label = if (groupAccounts) SankeyLabel.Income else SankeyLabel.Text(name)
    graph.addNode(accountId, GraphNode(Account, label))
  }

  fun accountKey(id: String) = if (groupAccounts) ALL_ACCOUNTS else id

  for (entry in entries) {
    val value = abs(entry.total)
    val isNegative = entry.total < 0
    val account = accountKey(entry.accountId)
    val negativeKey = entry.categoryId + NEGATIVE_SUFFIX
    val categoryLabel = SankeyLabel.Text(entry.category)

    when {
      entry.isIncome && isNegative -> {
        // Account > Income category
        addAccount(entry.accountId, entry.accountName)
        graph.addNode(negativeKey, GraphNode(CategoryGroup, categoryLabel, true))
        graph.addLink(account, negativeKey, value)
      }

      entry.isIncome -> {
        // Payee > Income category > Account
        graph.addNode(entry.categoryId, GraphNode(IncomeCategory, categoryLabel))
        addAccount(entry.accountId, entry.accountName)
        graph.addLink(entry.categoryId, account, value)
        if (entry.payeeId != null) {
          val payeeLabel = SankeyLabel.Text(entry.payeeName.orEmpty())
          graph.addNode(entry.payeeId, GraphNode(IncomePayee, payeeLabel))
          graph.addLink(entry.payeeId, entry.categoryId, value)
        }
      }

      isNegative -> {
        // Account > Category group > Category
        addAccount(entry.accountId, entry.accountName)
        val groupLabel = SankeyLabel.Text(entry.categoryGroup)
        graph.addNode(entry.categoryGroupId, GraphNode(CategoryGroup, groupLabel))
        graph.addNode(entry.categoryId, GraphNode(Category, categoryLabel))
        graph.addLink(account, entry.categoryGroupId, value)
        graph.addLink(entry.categoryGroupId, entry.categoryId, value)
      }

      else -> {
        // Payee > Refunded expense category > Account
        graph.addNode(negativeKey, GraphNode(IncomeCategory, categoryLabel))
        addAccount(entry.accountId, entry.accountName)
        graph.addLink(negativeKey, account, value)
        val payeeKey = entry.payeeId ?: (entry.categoryId + NO_PAYEE_SUFFIX)
        val payeeLabel: SankeyLabel =
          if (entry.payeeId == null) NoPayee else SankeyLabel.Text(entry.payeeName.orEmpty())
        graph.addNode(payeeKey, GraphNode(IncomePayee, payeeLabel))
        graph.addLink(payeeKey, negativeKey, value)
      }
    }
  }

  if (!groupAccounts) {
    for (pair in transfers) {
      addAccount(pair.fromAccountId, pair.fromAccountName)
      addAccount(pair.toAccountId, pair.toAccountName)
      graph.addLink(pair.fromAccountId, pair.toAccountId, pair.amount)
    }
  }

  return graph
}

// Nets each category and payee's flows across all accounts, so payments and deposits in different
// accounts cancel out instead of both being drawn
internal fun aggregateAccounts(entries: List<SankeyEntry>): List<SankeyEntry> {
  val totals = LinkedHashMap<Pair<String, String?>, SankeyEntry>()
  for (entry in entries) {
    val key = entry.categoryId to entry.payeeId
    val existing = totals[key]
    totals[key] =
      existing?.copy(total = existing.total + entry.total)
        ?: entry.copy(accountId = ALL_ACCOUNTS, accountName = ALL_ACCOUNTS)
  }
  return totals.values.filter { it.total != 0L }
}

private fun budgetGraph(budget: SankeyBudget, start: YearMonth, end: YearMonth) =
  Graph().apply {
    addNode(BUDGETED, GraphNode(Budget, Budgeted))
    addNode(AVAILABLE_INCOME, GraphNode(Account, AvailableFunds))

    for (entry in budget.entries) {
      when {
        entry.isIncome -> {
          // Income category > Available funds
          addNode(entry.categoryId, GraphNode(IncomeCategory, SankeyLabel.Text(entry.category)))
          addLink(entry.categoryId, AVAILABLE_INCOME, entry.value)
        }

        entry.value >= 0 -> {
          // Budgeted > Category group > Category
          addNode(
            entry.categoryGroupId,
            GraphNode(CategoryGroup, SankeyLabel.Text(entry.categoryGroup)),
          )
          addNode(entry.categoryId, GraphNode(Category, SankeyLabel.Text(entry.category)))
          addLink(entry.categoryGroupId, entry.categoryId, entry.value)
          addLink(BUDGETED, entry.categoryGroupId, entry.value)
          addLink(AVAILABLE_INCOME, BUDGETED, entry.value)
        }

        else -> {
          // Money taken back out of a category goes into the budget
          val label = SankeyLabel.FromCategory(entry.category)
          addNode(entry.categoryId, GraphNode(Account, label, isNegative = true))
          addLink(entry.categoryId, BUDGETED, abs(entry.value))
          addLink(AVAILABLE_INCOME, BUDGETED, entry.value)
        }
      }
    }

    if (budget.toBudget > 0) {
      addNode(TO_BUDGET, GraphNode(CategoryGroup, ToBudget))
      addLink(AVAILABLE_INCOME, TO_BUDGET, budget.toBudget)
    } else {
      addNode(TO_BUDGET, GraphNode(Account, Overbudgeted, isNegative = true))
      addLink(TO_BUDGET, BUDGETED, abs(budget.toBudget))
      addLink(AVAILABLE_INCOME, BUDGETED, -abs(budget.toBudget))
    }

    addNode(
      FROM_PREVIOUS_MONTH,
      GraphNode(IncomeCategory, SankeyLabel.FromMonth(start.minusMonth())),
    )
    addLink(FROM_PREVIOUS_MONTH, AVAILABLE_INCOME, budget.fromPreviousMonth)
    addNode(FOR_NEXT_MONTH, GraphNode(Budget, SankeyLabel.ForMonth(end.plusMonth())))
    addLink(AVAILABLE_INCOME, FOR_NEXT_MONTH, budget.forNextMonth)
    addNode(LAST_MONTH_OVERSPENT, GraphNode(Budget, Overspent))
    addLink(AVAILABLE_INCOME, LAST_MONTH_OVERSPENT, abs(budget.lastMonthOverspent))
  }

private fun Graph.addNode(key: String, node: GraphNode) {
  if (key !in this) put(key, node)
}

private fun Graph.addLink(from: String, to: String, value: Long) {
  val node = get(from) ?: return
  node.to[to] = (node.to[to] ?: 0L) + value
}

private fun Graph.nodeValue(key: String): Long {
  val incoming = values.sumOf { it.to[key] ?: 0L }
  val outgoing = get(key)?.to?.values?.sum() ?: 0L
  return max(incoming, outgoing)
}

private fun String.isOther() = endsWith(OTHER_SUFFIX)

private fun String.isGroupable(node: GraphNode) =
  !isOther() && this !in STRUCTURAL_KEYS && !node.isNegative

// groupOtherCategories() in sankey-spreadsheet.ts. Moves nodes under the percentage of their
// column into one "Other" node per layer, but only when at least two would go, so a lone node keeps
// its name. Accounts are left alone
private fun groupByPercentage(graph: Graph, percentage: Double, grouped: GroupedItems) {
  if (percentage >= NO_SANKEY_GROUPING) return
  val columns = columns(graph)
  val values = graph.keys.associateWith { graph.nodeValue(it) }
  val totals =
    graph.keys
      .groupingBy { percentGroup(graph, columns, it) }
      .fold(0L) { total, key ->
        total + values.getValue(key)
      }

  for (layer in SankeyLayer.entries.filter { it != Account }) {
    val small =
      graph
        .filter { [key, node] ->
          // Skips the "Other" nodes made for earlier layers, which have no value here
          val value = values[key] ?: return@filter false
          val total = totals.getValue(percentGroup(graph, columns, key))
          node.layer == layer &&
            key.isGroupable(node) &&
            value > 0 &&
            Percent(value, total).doubleValue < percentage
        }
        .keys
    if (small.size < 2) continue
    small.forEach { key -> moveToOther(graph, key, column = null, grouped) }
  }
}

// Moves the smallest nodes of any column taller than maxNodes into "Other", counting only the
// layers on show
private fun groupToFit(
  graph: Graph,
  maxNodes: Int,
  from: SankeyLayer,
  to: SankeyLayer,
  grouped: GroupedItems,
) {
  while (true) {
    val layout = graph.deepCopy()
    filterLayers(layout, from, to)
    cleanUpNodes(layout)
    val columns = columns(layout)
    val smallest =
      columns.keys
        .groupBy { columns.getValue(it) }
        .entries
        .sortedBy { it.key }
        .firstNotNullOfOrNull { [_, keys] -> smallestToGroup(graph, keys, columns, maxNodes) }
        ?: return
    val column = columns.getValue(smallest).takeIf { graph.getValue(smallest).layer == Account }
    moveToOther(graph, smallest, column, grouped)
  }
}

private fun smallestToGroup(
  graph: Graph,
  column: List<String>,
  columns: Map<String, Int>,
  maxNodes: Int,
): String? {
  if (column.size <= maxNodes) return null
  val groupable = column.filter { key ->
    val node = graph.getValue(key)
    key.isGroupable(node) && graph.nodeValue(key) > 0
  }
  val first = groupable.firstOrNull() ?: return null
  // Moving a lone node into a new "Other" node wouldn't make the column any shorter
  val other = otherKey(graph.getValue(first), columns.getValue(first))
  if (groupable.size == 1 && other !in column) return null
  return groupable.minBy { graph.nodeValue(it) }
}

// Accounts can spread over several columns, but their percentages still describe the split between
// all accounts
private fun percentGroup(graph: Graph, columns: Map<String, Int>, key: String): Any =
  if (graph.getValue(key).layer == Account) SankeyLayer.Account else columns.getValue(key)

// Transfers spread accounts over several columns, and sharing one "Other" between them would make
// a cycle
private fun otherKey(node: GraphNode, column: Int?): String =
  if (node.layer == Account && column != null) {
    "${node.layer.key}-$column$OTHER_SUFFIX"
  } else {
    node.layer.key + OTHER_SUFFIX
  }

private fun moveToOther(graph: Graph, key: String, column: Int?, grouped: GroupedItems) {
  val node = graph[key] ?: return
  fun addGrouped(from: String, to: String, value: Long) {
    val items = grouped.getOrPut(from to to) { LinkedHashMap() }
    items[node.label] = (items[node.label] ?: 0L) + value
  }

  val otherKey = otherKey(node, column)
  graph.addNode(otherKey, GraphNode(node.layer, Other))

  for ([fromKey, from] in graph.entries.toList()) {
    val value = from.to.remove(key) ?: continue
    if (fromKey != otherKey) {
      graph.addLink(fromKey, otherKey, value)
      addGrouped(fromKey, otherKey, value)
    }
  }
  for ([toKey, value] in node.to) {
    if (toKey != otherKey) {
      graph.addLink(otherKey, toKey, value)
      addGrouped(otherKey, toKey, value)
    }
  }
  graph.remove(key)
}

private fun Graph.deepCopy(): Graph =
  mapValuesTo(Graph()) { [_, node] -> node.copy(to = LinkedHashMap(node.to)) }

private fun sortGraph(graph: Graph, sort: CategorySort, categoryOrder: List<String>): Graph {
  val values = graph.keys.associateWith { graph.nodeValue(it) }
  val byValue = graph.keys.sortedByDescending { values.getValue(it) }

  val order: MutableList<String> =
    when (sort) {
      Global -> byValue.toMutableList()

      BudgetOrder -> {
        val used = categoryOrder.filterTo(LinkedHashSet()) { it in graph }
        (used + graph.keys.filterNot { it in used }).toMutableList()
      }

      PerGroup,
      Unknown -> {
        byValue.toMutableList().apply {
          placeAround(graph, values, CategoryGroup, Category, after = true)
          placeAround(graph, values, IncomeCategory, IncomePayee, after = false)
        }
      }
    }

  // Negative nodes always go at the start of their layer, and "Other" nodes at the end
  graph.filterValues { it.isNegative }.keys.forEach { key -> order.moveToStart(key) }
  order.filter { it.isOther() }.forEach { key -> order.moveToEnd(key) }
  return order.associateWithTo(Graph()) { graph.getValue(it) }
}

// Moves each anchor's related nodes next to it, biggest first
private fun MutableList<String>.placeAround(
  graph: Graph,
  values: Map<String, Long>,
  anchorLayer: SankeyLayer,
  relatedLayer: SankeyLayer,
  after: Boolean,
) {
  val anchors = filter { graph[it]?.layer == anchorLayer }
  for (anchor in anchors) {
    val related =
      if (after) {
        graph.getValue(anchor).to.keys.filter { graph[it]?.layer == relatedLayer }
      } else {
        graph.filter { [_, n] -> n.layer == relatedLayer && anchor in n.to }.keys
      }
    val ordered = related.sortedByDescending { values.getValue(it) }
    removeAll(ordered.toSet())
    val index = indexOf(anchor)
    addAll(if (after) index + 1 else index, ordered)
  }
}

private fun MutableList<String>.moveToStart(key: String) {
  if (remove(key)) add(0, key)
}

private fun MutableList<String>.moveToEnd(key: String) {
  if (remove(key)) add(key)
}

private fun filterLayers(graph: Graph, from: SankeyLayer, to: SankeyLayer) {
  graph.values.removeAll { it.layer !in from..to }
  graph.values.forEach { node -> node.to.keys.retainAll(graph.keys) }
}

private fun cleanUpNodes(graph: Graph) {
  graph.values.forEach { node -> node.to.values.removeAll { it == 0L } }
  val hasIncoming = graph.values.flatMapTo(HashSet()) { it.to.keys }
  graph.entries.removeAll { [key, node] -> node.to.isEmpty() && key !in hasIncoming }
}

// Each layer takes one column, except accounts which spread over more when there are transfers
// between them
private fun columns(graph: Graph): Map<String, Int> {
  val accountDepths = accountDepths(graph)
  val columns = HashMap<String, Int>()
  var offset = 0
  for (layer in SankeyLayer.entries) {
    val keys = graph.filterValues { it.layer == layer }.keys
    if (keys.isEmpty()) continue
    keys.forEach { key -> columns[key] = offset + (accountDepths[key] ?: 0) }
    offset += keys.maxOf { accountDepths[it] ?: 0 } + 1
  }
  return columns
}

// Longest chain of transfers leading into each account
private fun accountDepths(graph: Graph): Map<String, Int> {
  val depths = HashMap<String, Int>()
  val visiting = HashSet<String>()

  fun depth(key: String): Int {
    depths[key]?.let {
      return it
    }
    if (!visiting.add(key)) return 0
    val parents = graph.filter { [_, n] -> n.layer == Account && key in n.to }.keys
    val result = parents.maxOfOrNull { depth(it) + 1 } ?: 0
    visiting.remove(key)
    depths[key] = result
    return result
  }

  graph.filterValues { it.layer == Account }.keys.forEach(::depth)
  return depths
}

private fun toSankeyGraph(graph: Graph, grouped: GroupedItems): SankeyGraph {
  val columns = columns(graph)
  val values = graph.keys.associateWith { graph.nodeValue(it) }
  val groupTotals =
    graph.keys
      .groupingBy { percentGroup(graph, columns, it) }
      .fold(0L) { total, key ->
        total + values.getValue(key)
      }
  val indices = graph.keys.withIndex().associate { [i, key] -> key to i }
  val colors = graph.mapValues { [key, node] -> nodeColor(key, node) }

  val nodes = graph.map { [key, node] ->
    SankeyNode(
      key = key,
      label = node.label,
      column = columns.getValue(key),
      value = Amount(values.getValue(key)),
      percent =
        Percent(values.getValue(key), groupTotals.getValue(percentGroup(graph, columns, key))),
      color = colors.getValue(key),
    )
  }

  val links = graph.flatMap { [sourceKey, source] ->
    source.to.map { [targetKey, value] ->
      val colorKey =
        when {
          source.isNegative -> sourceKey
          targetKey.endsWith(NEGATIVE_SUFFIX) -> targetKey
          source.layer in SOURCE_COLORED -> sourceKey
          else -> targetKey
        }
      SankeyLink(
        source = indices.getValue(sourceKey),
        target = indices.getValue(targetKey),
        value = Amount(value),
        color = colors.getValue(colorKey),
        grouped = grouped.itemsFor(sourceKey, targetKey),
      )
    }
  }

  return SankeyGraph(nodes = nodes.toImmutableList(), links = links.toImmutableList())
}

private fun GroupedItems.itemsFor(
  source: String,
  target: String,
): ImmutableList<SankeyGroupedItem> {
  val items = get(source to target) ?: return persistentListOf()
  return items.entries
    .sortedByDescending { it.value }
    .map { [label, value] -> SankeyGroupedItem(label, Amount(value)) }
    .toImmutableList()
}

private val SOURCE_COLORED =
  setOf<SankeyLayer>(
    IncomePayee,
    IncomeCategory,
    Account,
    CategoryGroup,
  )

// addColors() in sankey-spreadsheet.ts
private fun nodeColor(key: String, node: GraphNode): SankeyColor =
  when {
    node.isNegative || key == LAST_MONTH_OVERSPENT -> Negative
    key == TO_BUDGET -> Positive
    key == FROM_PREVIOUS_MONTH || key == FOR_NEXT_MONTH -> Neutral
    key == ALL_ACCOUNTS || key == BUDGETED || key == AVAILABLE_INCOME -> Primary
    else -> Palette(paletteIndex(key))
  }

// Uses the first few hex chars of the key (usually a UUID) as a stable random value
private fun paletteIndex(key: String): Int {
  val hex = key.filter { it in '0'..'9' || it.lowercaseChar() in 'a'..'f' }.take(COLOR_KEY_CHARS)
  return hex.ifEmpty { "0" }.toInt(HEX_RADIX) % PALETTE_SIZE
}

package aktual.budget.transactions.domain

import aktual.budget.db.dao.TransactionRow

fun TransactionRow.payeeOrTransferAccount(): String? = transferAccountName ?: payeeName

// A split shows the most common payee of its parts, the first to get there on a tie, and never its
// own. Mirrors packages/desktop-client/src/hooks/useDisplayPayee.tsx
fun displayPayee(children: List<TransactionRow>): TransactionRow? {
  val counts = mutableMapOf<Pair<String, Boolean>, Int>()
  var mostCommon: TransactionRow? = null
  var maxCount = 0
  for (child in children) {
    val name = child.payeeOrTransferAccount() ?: continue
    val payee = name to (child.transferAccountName != null)
    val count = counts.getOrElse(payee) { 0 } + 1
    counts[payee] = count
    if (count > maxCount) {
      maxCount = count
      mostCommon = child
    }
  }
  return mostCommon
}

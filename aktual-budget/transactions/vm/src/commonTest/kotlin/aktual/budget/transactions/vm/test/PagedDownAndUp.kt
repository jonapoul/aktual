package aktual.budget.transactions.vm.test

import aktual.budget.transactions.vm.Transaction
import androidx.paging.PagingSource
import androidx.paging.PagingSource.LoadParams

// The whole list, paged down from the top and then back up from the bottom
internal suspend fun <K : Any> PagingSource<K, Transaction>.pagedDownAndUp(
  pageSize: Int,
): Pair<List<Transaction>, List<Transaction>> {
  val down = mutableListOf(load(LoadParams.Refresh(null, pageSize, false)).asPage())
  while (true) {
    val key = down.last().nextKey ?: break
    down += load(LoadParams.Append(key, pageSize, false)).asPage()
  }
  val up = mutableListOf(down.last())
  while (true) {
    val key = up.last().prevKey ?: break
    up += load(LoadParams.Prepend(key, pageSize, false)).asPage()
  }
  return down.flatMap { it.data } to up.asReversed().flatMap { it.data }
}

package aktual.budget.transactions.vm.edit

import aktual.budget.db.dao.PayeeDao
import aktual.budget.model.AccountId
import aktual.budget.model.PayeeId
import aktual.budget.payees.domain.PayeeMerger
import aktual.budget.rules.domain.PayeeRename
import aktual.budget.rules.domain.PayeeRenameRules
import aktual.budget.transactions.domain.TransactionDraft
import aktual.core.utils.runCatchingCancellable
import aktual.di.BudgetCoroutineScope
import aktual.log
import dev.zacsweers.metro.Inject
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.launch

@Inject
internal class UnusedPayeesFinder(
  private val payeeDao: PayeeDao,
  private val payeeMerger: PayeeMerger,
  private val renameRules: PayeeRenameRules,
  private val budgetScope: BudgetCoroutineScope,
) {
  // As upstream's detectOrphanPayees: the old payees with no transactions left, to merge into the
  // first payee the edit changed to
  suspend fun find(
    before: TransactionDraft,
    after: TransactionDraft,
    transfers: Map<PayeeId, AccountId>,
  ): UnusedPayees? =
    runCatchingCancellable(
      attempt = { unusedPayees(before, after, transfers) },
      onFailure = { e ->
        log.w(e) { "Failed finding unused payees" }
        null
      },
    )

  // Merges the unused payees, and if asked adds a rule renaming them when they're imported again
  suspend fun merge(unused: UnusedPayees, addRenameRule: Boolean): EditTransactionEvent {
    val merge = payeeMerger.merge(unused.target.id, unused.payees.map { it.id })
    if (merge == null) return Saved
    val rename = if (addRenameRule) addRenameRule(unused) else null
    return EditTransactionEvent.MergedPayees(unused, merge, rename)
  }

  // The undo snackbar outlives the screen, so this runs in the budget's scope
  fun undo(event: EditTransactionEvent.MergedPayees) {
    budgetScope.launch {
      runCatchingCancellable(
        attempt = {
          event.rename?.let { renameRules.undo(it) }
          payeeMerger.undo(event.merge)
        },
        onFailure = { e -> log.e(e) { "Failed undoing merge into ${event.payees.target.id}" } },
      )
    }
  }

  private suspend fun unusedPayees(
    before: TransactionDraft,
    after: TransactionDraft,
    transfers: Map<PayeeId, AccountId>,
  ): UnusedPayees? {
    val target =
      after.changedPayees(before).firstOrNull()?.takeIf { it !in transfers } ?: return null
    val old = before.payees() - after.payees()
    if (old.isEmpty()) return null
    val unused = payeeDao.unused()
    val payees = old.filter { it in unused }.mapNotNull { id -> payeeOption(id) }
    if (payees.isEmpty()) return null
    val targetOption = payeeOption(target) ?: return null
    return UnusedPayees(payees.toImmutableList(), targetOption)
  }

  private suspend fun payeeOption(id: PayeeId): EntityOption<PayeeId>? =
    payeeDao.name(id)?.let { EntityOption(id, it) }

  // The merge's already done, so a rule that fails to save is only logged
  private suspend fun addRenameRule(unused: UnusedPayees): PayeeRename? =
    runCatchingCancellable(
      attempt = { renameRules.add(unused.payees.map { it.name }, unused.target.id) },
      onFailure = { e ->
        log.w(e) { "Failed adding rename rule to ${unused.target.id}" }
        null
      },
    )

  private fun TransactionDraft.payees(): Set<PayeeId> =
    (listOf(fields.payee) + parts.map { it.payee }).filterNotNullTo(LinkedHashSet())

  private fun TransactionDraft.changedPayees(before: TransactionDraft): List<PayeeId> {
    val oldParts = before.parts.associate { it.id to it.payee }
    val parent = fields.payee.takeIf { it != before.fields.payee }
    val parts = parts.filter { it.payee != oldParts[it.id] }.map { it.payee }
    return (listOf(parent) + parts).filterNotNull()
  }
}

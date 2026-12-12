package aktual.budget.prefs

import aktual.budget.model.BudgetId
import aktual.budget.model.DbMetadata
import aktual.budget.utils.BudgetFiles
import aktual.budget.utils.BudgetLocalPreferences
import aktual.core.model.BudgetServer
import aktual.core.model.ServerUrl
import aktual.core.model.urlOrNull
import aktual.core.utils.CoroutineContexts
import aktual.di.AppCoroutineScope
import aktual.di.BudgetScope
import aktual.log
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.binding
import kotlinx.coroutines.ExperimentalForInheritanceCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okio.IOException

@OptIn(ExperimentalForInheritanceCoroutinesApi::class)
@SingleIn(BudgetScope::class)
@ContributesBinding(BudgetScope::class, binding<BudgetLocalPreferences>())
class BudgetLocalPreferencesImpl
private constructor(
  private val id: BudgetId,
  private val server: ServerUrl?,
  private val files: BudgetFiles,
  private val coroutineScope: AppCoroutineScope,
  private val contexts: CoroutineContexts,
  private val delegate: MutableStateFlow<DbMetadata>,
) : BudgetLocalPreferences, MutableStateFlow<DbMetadata> by delegate {
  private val writeMutex = Mutex()

  @Inject
  constructor(
    id: BudgetId,
    initial: DbMetadata,
    server: BudgetServer,
    files: BudgetFiles,
    coroutineScope: AppCoroutineScope,
    contexts: CoroutineContexts,
  ) : this(
    id = id,
    server = server.urlOrNull,
    files = files,
    coroutineScope = coroutineScope,
    contexts = contexts,
    delegate = MutableStateFlow(initial),
  )

  override fun compareAndSet(expect: DbMetadata, update: DbMetadata): Boolean {
    val updated = delegate.compareAndSet(expect, update)
    if (updated && expect != update) {
      coroutineScope.launch(contexts.io) {
        writeMutex.withLock {
          try {
            files.writeMetadata(id, server, update)
          } catch (e: IOException) {
            // The budget's directory can be deleted while this is pending, e.g. closing the demo
            log.e(TAG, e) { "Failed writing metadata for $id" }
          }
        }
      }
    }
    return updated
  }

  private companion object {
    const val TAG = "BudgetLocalPreferencesImpl"
  }
}

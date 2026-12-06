package aktual.budget.list.vm

import aktual.api.model.sync.UserFile
import aktual.api.model.sync.UserWithAccess
import aktual.budget.model.Budget
import aktual.budget.model.BudgetId
import aktual.budget.model.BudgetUserWithAccess
import aktual.budget.model.DbMetadata
import aktual.budget.model.DbMetadataKey.Companion.BudgetName
import aktual.budget.model.DbMetadataKey.Companion.CloudFileId
import aktual.budget.model.DbMetadataKey.Companion.EncryptKeyId
import aktual.budget.model.DbMetadataKey.Companion.GroupId
import aktual.budget.model.LocalBudget
import aktual.budget.utils.BudgetFiles
import aktual.core.model.KeyId
import aktual.core.model.ServerUrl
import aktual.core.utils.CoroutineContexts
import aktual.di.BudgetGraph
import aktual.di.RunLevelState
import aktual.log
import aktual.prefs.KeyPreferences
import dev.zacsweers.metro.Inject
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.withContext
import okio.IOException

@Inject
class BudgetReconciler
internal constructor(
  private val server: ServerUrl,
  private val files: BudgetFiles,
  private val keyPreferences: KeyPreferences,
  private val contexts: CoroutineContexts,
  private val accessChecker: BudgetAccessChecker,
  private val runLevelState: RunLevelState,
) {
  // Reconcile runs every half second, so only ask the server once per fetched file list
  private var checkedRemote: List<UserFile>? = null
  private val deniedByCloudId = mutableMapOf<BudgetId, Boolean>()

  suspend fun reconcile(remote: List<UserFile>?): List<Budget> {
    val locals = withContext(contexts.io) { files.listLocal(server) }
    val localsByCloudId =
      locals.mapNotNull { local -> local.metadata?.cloudFileIdOrNull?.let { it to local } }.toMap()
    // A downloaded budget's directory is named after its cloud file id, so also match locals by
    // directory id. This covers the window during/just after a download where metadata.json hasn't
    // been written yet, which would otherwise emit both a Remote and a Local entry sharing the same
    // directoryId and crash the list with a duplicate Compose key
    val localsById = locals.associateBy { it.id }

    if (remote == null) {
      return locals.map { it.toOfflineBudget() }.sortedBy { it.name }
    }

    val matchedLocalIds = mutableSetOf<BudgetId>()
    val out = mutableListOf<Budget>()

    for (file in remote.filter { it.deleted == 0 }) {
      val local = localsByCloudId[file.fileId] ?: localsById[file.fileId]
      if (local != null) moveToServer(local.id)
      val encryptKeyId = file.encryptKeyId?.value
      val hasKey = file.encryptKeyId in keyPreferences
      val users = file.usersWithAccess.toModelList()

      out +=
        if (local != null) {
          matchedLocalIds += local.id
          val localGroupId = local.metadata?.get(GroupId)
          if (localGroupId == file.groupId) {
            Budget.Synced(
              name = file.name,
              hasKey = hasKey,
              encryptKeyId = encryptKeyId,
              cloudFileId = file.fileId,
              groupId = file.groupId,
              owner = file.owner?.value,
              usersWithAccess = users,
              localId = local.id,
            )
          } else {
            Budget.Detached(
              name = file.name,
              hasKey = hasKey,
              encryptKeyId = encryptKeyId,
              cloudFileId = file.fileId,
              groupId = file.groupId,
              owner = file.owner?.value,
              usersWithAccess = users,
              localId = local.id,
            )
          }
        } else {
          Budget.Remote(
            name = file.name,
            hasKey = hasKey,
            encryptKeyId = encryptKeyId,
            cloudFileId = file.fileId,
            groupId = file.groupId,
            owner = file.owner?.value,
            usersWithAccess = users,
          )
        }
    }

    if (remote !== checkedRemote) {
      checkedRemote = remote
      deniedByCloudId.clear()
    }

    for (local in locals) {
      if (local.id in matchedLocalIds) continue
      local.toUnmatched()?.let { out += it }
    }

    return out.sortedBy { it.name }
  }

  // Budgets downloaded before each server got its own folder sit in the shared one, so move them
  // once their server lists them. The open budget's database is in use, so it waits until closed
  private suspend fun moveToServer(id: BudgetId) {
    if (runLevelState[BudgetGraph::class]?.id == id) return
    try {
      val moved = withContext(contexts.io) { files.moveToServer(id, server) }
      if (moved) log.i { "Moved $id into $server's folder" }
    } catch (e: IOException) {
      log.w(e) { "Failed moving $id into $server's folder" }
    }
  }

  /** Null when another user of this server downloaded it here, since they still see it. */
  private suspend fun LocalBudget.toUnmatched(): Budget? {
    val cloudId = metadata?.cloudFileIdOrNull ?: return toLocal()
    return if (isDenied(cloudId)) null else toBroken(cloudId)
  }

  private suspend fun isDenied(cloudId: BudgetId): Boolean =
    deniedByCloudId.getOrPut(cloudId) { accessChecker.isDenied(cloudId) }

  private suspend fun LocalBudget.toOfflineBudget(): Budget {
    val cloudId = metadata?.cloudFileIdOrNull
    return if (cloudId != null) toUnknown(cloudId) else toLocal()
  }

  private suspend fun LocalBudget.toUnknown(cloudId: BudgetId): Budget.Unknown {
    val md = metadata
    return Budget.Unknown(
      name = md?.get(BudgetName) ?: id.value,
      hasKey = md?.encryptKeyIdOrNull?.let { KeyId(it) } in keyPreferences,
      encryptKeyId = md?.encryptKeyIdOrNull,
      cloudFileId = cloudId,
      groupId = md?.get(GroupId).orEmpty(),
      localId = id,
    )
  }

  private suspend fun LocalBudget.toBroken(cloudId: BudgetId): Budget.Broken {
    val md = metadata
    return Budget.Broken(
      name = md?.get(BudgetName) ?: id.value,
      hasKey = md?.encryptKeyIdOrNull?.let { KeyId(it) } in keyPreferences,
      encryptKeyId = md?.encryptKeyIdOrNull,
      cloudFileId = cloudId,
      groupId = md?.get(GroupId).orEmpty(),
      localId = id,
    )
  }

  private suspend fun LocalBudget.toLocal(): Budget.Local =
    Budget.Local(
      id = id,
      name = metadata?.get(BudgetName) ?: id.value,
      hasKey = metadata?.encryptKeyIdOrNull?.let { KeyId(it) } in keyPreferences,
      encryptKeyId = metadata?.encryptKeyIdOrNull,
    )
}

private fun List<UserWithAccess>.toModelList(): ImmutableList<BudgetUserWithAccess> = map { user ->
  BudgetUserWithAccess(
    userId = user.userId.value,
    userName = user.userName,
    displayName = user.displayName,
    isOwner = user.isOwner,
  )
}
  .toImmutableList()

private val DbMetadata.cloudFileIdOrNull: BudgetId?
  get() = get(CloudFileId)

private val DbMetadata.encryptKeyIdOrNull: String?
  get() = get(EncryptKeyId)

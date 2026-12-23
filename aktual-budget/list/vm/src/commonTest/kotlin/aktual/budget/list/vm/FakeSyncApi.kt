package aktual.budget.list.vm

import aktual.api.client.SyncApi
import aktual.api.client.SyncDownloadState
import aktual.api.model.sync.DeleteUserFileRequest
import aktual.api.model.sync.DeleteUserFileResponse
import aktual.api.model.sync.GetUserFileInfoResponse
import aktual.api.model.sync.GetUserKeyRequest
import aktual.api.model.sync.GetUserKeyResponse
import aktual.api.model.sync.ListUserFilesResponse
import aktual.api.model.sync.UserFile
import aktual.budget.model.BudgetId
import aktual.core.model.Token
import kotlinx.coroutines.flow.Flow
import okio.Path

internal class FakeSyncApi(var userFiles: () -> List<UserFile> = { emptyList() }) : SyncApi {
  val deletes = mutableListOf<DeleteUserFileRequest>()

  override suspend fun fetchUserFiles(token: Token) = ListUserFilesResponse.Success(userFiles())

  override suspend fun delete(body: DeleteUserFileRequest): DeleteUserFileResponse.Success {
    deletes += body
    return DeleteUserFileResponse.Success("ok")
  }

  override fun downloadUserFile(
    token: Token,
    budgetId: BudgetId,
    path: Path,
  ): Flow<SyncDownloadState> = error("Unused")

  override suspend fun fetchUserFileInfo(
    token: Token,
    budgetId: BudgetId,
  ): GetUserFileInfoResponse.Success = error("Unused")

  override suspend fun fetchUserKey(body: GetUserKeyRequest): GetUserKeyResponse.Success =
    error("Unused")
}

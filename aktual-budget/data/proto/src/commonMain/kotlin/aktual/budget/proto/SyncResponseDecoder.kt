package aktual.budget.proto

import aktual.budget.model.DbMetadata
import aktual.budget.model.SyncResponse
import okio.ByteString

fun interface SyncResponseDecoder {
  suspend operator fun invoke(bytes: ByteString, metadata: DbMetadata): SyncResponse
}

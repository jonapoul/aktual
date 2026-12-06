package aktual.budget.sync.vm

import aktual.api.model.sync.EncryptMeta
import aktual.api.model.sync.UserFile
import aktual.budget.encryption.DecryptResult
import aktual.budget.encryption.FileDecrypter
import aktual.budget.model.BudgetId
import aktual.budget.utils.BudgetFiles
import aktual.core.model.KeyId
import aktual.core.model.Password
import aktual.log
import aktual.prefs.KeyPreferences
import dev.zacsweers.metro.Inject
import okio.Path

@Inject
internal class BudgetDecrypter(
  private val decrypter: FileDecrypter,
  private val files: BudgetFiles,
  private val keyFetcher: KeyFetcher,
  private val keyPreferences: KeyPreferences,
) {
  // Copies an unencrypted download to where a decrypted one would go
  suspend fun decrypt(budgetId: BudgetId, userFile: UserFile, path: Path): DecryptResult {
    val meta = userFile.encryptMeta
    return if (meta != null) {
      decrypter(userFile.fileId, meta, path)
    } else {
      val targetPath = files.decryptedZip(budgetId)
      files.fileSystem.copy(source = path, target = targetPath)
      DecryptResult.NotNeeded(targetPath)
    }
  }

  // Fetches and saves the key the password unlocks, then decrypts. Null if the password is wrong
  suspend fun decrypt(
    budgetId: BudgetId,
    password: Password,
    meta: EncryptMeta,
    keyId: KeyId,
    path: Path,
  ): DecryptResult? =
    when (val fetched = keyFetcher(budgetId, keyPassword = password)) {
      TestFailure -> {
        log.w { "Wrong key password" }
        null
      }

      is FetchKeyResult.Success -> {
        keyPreferences[keyId] = fetched.key
        decrypter(budgetId, meta, path)
      }

      else -> {
        log.w { "Failed fetching keys: $fetched" }
        FailedFetchingKey
      }
    }
}

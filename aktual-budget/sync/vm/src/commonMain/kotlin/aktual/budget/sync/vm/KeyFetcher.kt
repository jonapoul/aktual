package aktual.budget.sync.vm

import aktual.api.client.SyncApi
import aktual.api.model.account.FailureReason
import aktual.api.model.sync.GetUserKeyRequest
import aktual.api.model.sync.GetUserKeyResponse
import aktual.budget.encryption.BufferDecrypter
import aktual.budget.encryption.generateKeyFromPassword
import aktual.budget.encryption.keyDerivationIterations
import aktual.budget.model.BudgetId
import aktual.core.model.Password
import aktual.core.model.Token
import aktual.core.utils.CoroutineContexts
import aktual.core.utils.requireMessage
import aktual.core.utils.runCatchingCancellable
import aktual.log
import aktual.prefs.KeyPreferences
import dev.zacsweers.metro.Inject
import io.ktor.client.call.body
import io.ktor.client.plugins.ResponseException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import okio.Buffer

@Inject
class KeyFetcher
internal constructor(
  private val token: Token,
  private val syncApi: SyncApi,
  private val contexts: CoroutineContexts,
  private val keyPreferences: KeyPreferences,
  private val decrypter: BufferDecrypter,
) {
  suspend operator fun invoke(budgetId: BudgetId, keyPassword: Password): FetchKeyResult {
    log.d { "Fetching key for $budgetId" }
    val response =
      runCatchingCancellable(
        attempt = {
          val request = GetUserKeyRequest(budgetId, token)
          withContext(contexts.io) { syncApi.fetchUserKey(request) }
        },
        onFailure = { e ->
          if (e is ResponseException) {
            log.e(e) { "Failed fetching key for $budgetId" }
            return e.parseFailure()
          }
          log.e(e) { "Failed fetching key for $budgetId" }
          return FetchKeyResult.IOFailure(e.requireMessage())
        },
      )

    val (keyId, salt, test) = response.data
    val iterations = keyDerivationIterations(test.kdf?.algorithm, test.kdf?.iterations)
    if (iterations == null) {
      log.w { "Unsupported key derivation for $budgetId: ${test.kdf}" }
      return UnsupportedKey
    }

    val key =
      withContext(contexts.default) {
        generateKeyFromPassword(keyPassword, salt, iterations)
      }
    keyPreferences[keyId] = key.encoded

    try {
      val buffer = Buffer()
      buffer.write(test.value)
      val decrypted = decrypter(test.meta, buffer)
      if (decrypted is Failure) {
        error("Invalid password: $decrypted")
      }

      log.i { "Decrypted data successfully with test!" }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      log.e(e) { "Failed decrypting test buffer for $budgetId with keyId=$keyId" }
      return TestFailure
    } finally {
      // This is only inserted for the sake of the decryption test
      withContext(NonCancellable) { keyPreferences.delete(keyId) }
    }

    return FetchKeyResult.Success(key.encoded)
  }

  // The body isn't always JSON, e.g. a 403 comes back as HTML
  private suspend fun ResponseException.parseFailure(): FetchKeyResult =
    runCatchingCancellable(
      attempt = {
        FetchKeyResult.ResponseFailure(response.body<GetUserKeyResponse.Failure>().reason)
      },
      onFailure = {
        FetchKeyResult.ResponseFailure(FailureReason("http-${response.status.value}"))
      },
    )
}

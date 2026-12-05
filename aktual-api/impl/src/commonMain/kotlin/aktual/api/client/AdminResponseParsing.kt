package aktual.api.client

import aktual.api.model.account.FailureReason
import aktual.api.model.admin.AdminResponse
import aktual.api.model.banksync.BankSyncEnvelope
import io.ktor.client.call.body
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType.Application.Json
import io.ktor.http.contentType
import io.ktor.http.isSuccess

// Listings have no envelope, just the array
internal suspend inline fun <reified T> parseAdminList(
  response: HttpResponse,
): AdminResponse<List<T>> =
  if (response.isJson() && response.status.isSuccess()) {
    AdminResponse.Success(response.body<List<T>>())
  } else {
    parseAdmin<List<T>>(response)
  }

internal suspend inline fun <reified T> parseAdmin(response: HttpResponse): AdminResponse<T> {
  // Servers without these endpoints serve the web app's HTML instead
  if (!response.isJson()) return Unsupported
  val envelope = response.body<BankSyncEnvelope<T>>()
  val data = envelope.data
  return if (envelope.isOk && data != null) {
    AdminResponse.Success(data)
  } else {
    AdminResponse.Failed(envelope.reason?.let(::FailureReason))
  }
}

internal fun HttpResponse.isJson(): Boolean = contentType()?.match(Json) == true

internal inline fun <T, R> AdminResponse<T>.map(transform: (T) -> R): AdminResponse<R> =
  when (this) {
    is Success -> AdminResponse.Success(transform(data))
    is Failed -> AdminResponse.Failed(reason)
    Unsupported -> Unsupported
  }

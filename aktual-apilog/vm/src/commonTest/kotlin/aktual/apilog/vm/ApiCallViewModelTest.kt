package aktual.apilog.vm

import aktual.apilog.ApiBody
import aktual.apilog.ApiCallId
import aktual.apilog.ApiMessage
import aktual.apilog.RecordedApiCall
import aktual.budget.proto.SyncBodyMessage
import aktual.budget.proto.SyncRequestBody
import aktual.budget.proto.SyncResponseBody
import aktual.core.utils.TimeZoneProvider
import aktual.prefs.AppLockAuthenticator
import aktual.test.FakeSecurityPreferences
import aktual.test.TestCoroutineContexts
import aktual.test.standardDispatcher
import aktual.test.viewModelContext
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.doesNotContain
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isInstanceOf
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import assertk.assertions.prop
import kotlin.test.Test
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import okio.ByteString.Companion.encodeUtf8

class ApiCallViewModelTest {
  private val repository = FakeApiCallRepository()
  private val security = FakeSecurityPreferences()
  private val authenticator = FakeAppLockAuthenticator()
  private var syncDecoder = FakeSyncBodyDecoder()

  @Test
  fun `Loads the call with formatted bodies`() = runTest {
    repository.recorded[ApiCallId(1)] = RecordedApiCall(ApiCallId(1), apiCall())

    viewModel(ApiCallId(1)).state.test {
      assertThat(awaitItem()).isEqualTo(Loading)
      val call = awaitItem()
      assertThat(call).isInstanceOf<ApiCallState.Loaded>().prop(ApiCallState.Loaded::call).given {
        details ->
        assertThat(details.method).isEqualTo("POST")
        assertThat(details.time).isEqualTo(LocalDateTime(2026, 12, 20, 12, 0))
        assertThat(details.error).isNull()
        assertThat(details.response?.body)
          .isNotNull()
          .isInstanceOf<ApiBodyContent.Text>()
          .prop(ApiBodyContent.Text::text)
          .isEqualTo(
            """
            {
              "status": "ok"
            }
            """
              .trimIndent(),
          )
        assertThat(details.curl).isEqualTo(ApiCallFormatter.curl(apiCall()))
      }
    }
  }

  @Test
  fun `Missing call`() = runTest {
    viewModel(ApiCallId(2)).state.test {
      assertThat(awaitItem()).isEqualTo(Loading)
      assertThat(awaitItem()).isEqualTo(Missing)
    }
  }

  @Test
  fun `Sync values stay hidden until revealed, and exports keep them hidden`() = runTest {
    syncDecoder = FakeSyncBodyDecoder(SyncRequest, SyncResponse)
    repository.recorded[ApiCallId(3)] = RecordedApiCall(ApiCallId(3), syncCall())

    val viewModel = viewModel(ApiCallId(3))
    viewModel.state.test {
      assertThat(awaitItem()).isEqualTo(Loading)
      val hidden = awaitItem() as Loaded
      assertThat(hidden.canReveal).isTrue()
      assertThat(hidden.revealed).isFalse()
      assertThat(hidden.call.requestBody()).isEqualTo(Text(SyncRequest.toText(), copyable = true))

      viewModel.reveal()
      val shown = awaitItem() as Loaded
      assertThat(shown.revealed).isTrue()
      assertThat(shown.call.requestBody())
        .isEqualTo(Text(SyncRequest.toText(reveal = true), copyable = false))
      assertThat(shown.call.text).isEqualTo(hidden.call.text)
      assertThat(shown.call.text).doesNotContain("N:-2500")
    }
  }

  @Test
  fun `Revealing asks for the app lock when it's on`() = runTest {
    syncDecoder = FakeSyncBodyDecoder(SyncRequest, SyncResponse)
    repository.recorded[ApiCallId(3)] = RecordedApiCall(ApiCallId(3), syncCall())
    security.appLockEnabled.set(true)

    val viewModel = viewModel(ApiCallId(3))
    viewModel.state.test {
      skipItems(2)

      viewModel.reveal()
      advanceUntilIdle()
      assertThat(authenticator.calls).isEqualTo(1)
      expectNoEvents()

      authenticator.result = true
      viewModel.reveal()
      assertThat((awaitItem() as Loaded).revealed).isTrue()
      assertThat(authenticator.calls).isEqualTo(2)
    }
  }

  @Test
  fun `Other calls have nothing to reveal`() = runTest {
    repository.recorded[ApiCallId(1)] = RecordedApiCall(ApiCallId(1), apiCall())
    viewModel(ApiCallId(1)).state.test {
      skipItems(1)
      assertThat((awaitItem() as Loaded).canReveal).isFalse()
    }
  }

  private fun ApiCallDetails.requestBody() =
    (request.body as ApiBodyContent.Text).let { Text(it.text, it.copyable) }

  private data class Text(val text: String, val copyable: Boolean)

  private fun syncCall() =
    apiCall(
      url = "https://example.com/sync/sync",
      request = syncMessage(),
      response = syncMessage(),
    )

  private fun syncMessage() =
    ApiMessage(
      headers = emptyList(),
      contentType = "application/actual-sync",
      body = ApiBody("proto".encodeUtf8(), size = 5, truncated = false),
    )

  private class FakeAppLockAuthenticator : AppLockAuthenticator {
    var result = false
    var calls = 0

    override fun isAvailable(): Boolean = true

    override suspend fun authenticate(): Boolean {
      calls++
      return result
    }
  }

  private fun TestScope.viewModel(id: ApiCallId) =
    ApiCallViewModel(
      id = id,
      repository = repository,
      timeZones = TimeZoneProvider { TimeZone.UTC },
      contexts = TestCoroutineContexts(standardDispatcher),
      syncDecoder = syncDecoder,
      security = security,
      authenticator = authenticator,
      viewModelContext = viewModelContext,
    )

  private companion object {
    val SyncRequest =
      SyncRequestBody(
        fileId = "file",
        groupId = "group",
        keyId = null,
        since = "since",
        messages =
          listOf(SyncBodyMessage.Plain("t1", "transactions", "row-1", "amount", "N:-2500")),
      )

    val SyncResponse = SyncResponseBody(merkle = "{}", messages = emptyList())
  }
}

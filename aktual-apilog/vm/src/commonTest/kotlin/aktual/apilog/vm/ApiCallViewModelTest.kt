package aktual.apilog.vm

import aktual.apilog.ApiCallId
import aktual.apilog.RecordedApiCall
import aktual.core.utils.TimeZoneProvider
import aktual.test.TestCoroutineContexts
import aktual.test.standardDispatcher
import aktual.test.viewModelContext
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.prop
import kotlin.test.Test
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone

class ApiCallViewModelTest {
  private val repository = FakeApiCallRepository()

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

  private fun TestScope.viewModel(id: ApiCallId) =
    ApiCallViewModel(
      id = id,
      repository = repository,
      timeZones = TimeZoneProvider { TimeZone.UTC },
      contexts = TestCoroutineContexts(standardDispatcher),
      syncDecoder = FakeSyncBodyDecoder(),
      viewModelContext = viewModelContext,
    )
}

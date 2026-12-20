package aktual.account.vm

import aktual.apilog.ApiCallRecorder
import aktual.core.model.ServerUrl
import aktual.core.model.Token
import aktual.core.tls.CertificateFingerprint
import aktual.core.tls.CertificateInfo
import aktual.core.tls.HostAndPort
import aktual.core.tls.RejectedCertificates
import aktual.core.tls.TrustedCertificates
import aktual.core.utils.LocalNetworkPermission
import aktual.di.AppGraph
import aktual.di.AppScope
import aktual.di.RunLevelController
import aktual.prefs.AppPreferences
import aktual.test.FakeApiCallRecorder
import aktual.test.MockEngineInterceptor
import aktual.test.TestCoroutineContainer
import aktual.test.TestCoroutineContexts
import aktual.test.TestHttpContainer
import aktual.test.assertThatNextEmission
import aktual.test.assertThatNextEmissionIsEqualTo
import aktual.test.clear
import aktual.test.respondJson
import aktual.test.standardDispatcher
import androidx.lifecycle.viewmodel.CreationExtras
import app.cash.burst.InterceptTest
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isInstanceOf
import assertk.assertions.isNotEqualTo
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import assertk.assertions.prop
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.createDynamicGraph
import java.io.IOException
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ServerUrlViewModelTest {
  @InterceptTest val mockEngineInterceptor = MockEngineInterceptor()
  private val mockEngine = mockEngineInterceptor.engine

  // Real
  private lateinit var viewModel: ServerUrlViewModel
  private lateinit var appGraph: TestAppGraph

  // Mock
  private val localNetworkPermission = FakeLocalNetworkPermission()

  @AfterTest
  fun after() {
    appGraph.close()
  }

  private fun runServerUrlTest(action: suspend TestScope.() -> Unit) = runTest {
    val contexts = TestCoroutineContexts(standardDispatcher)
    appGraph =
      createDynamicGraph<TestAppGraph>(
        TestCoroutineContainer(backgroundScope, contexts),
        TestHttpContainer(mockEngine),
        FakeLocalNetworkContainer(localNetworkPermission),
        FakeApiCallRecorderContainer(),
      )

    appGraph.preferences.serverUrl.set(EXAMPLE_URL)
    appGraph.runLevelController.init(listOf(appGraph))

    advanceUntilIdle()

    viewModel =
      appGraph.metroViewModelFactory.create(ServerUrlViewModel::class, CreationExtras.Empty)
    action()
  }

  @Test
  fun `Nav to login when typing and clicking confirm if already bootstrapped`() = runServerUrlTest {
    viewModel.navDestination.receiveAsFlow().test(timeout = TURBINE_TIMEOUT) {
      // Given we're currently not navigating, and the API returns that we're bootstrapped
      advanceUntilIdle()
      ensureAllEventsConsumed()
      setBootstrapResponse(bootstrapped = true)

      // When
      viewModel.onSelectProtocol(EXAMPLE_URL.protocol)
      viewModel.onEnterUrl(EXAMPLE_URL.baseUrl)
      viewModel.onClickConfirm()

      // Then
      assertThatNextEmissionIsEqualTo(ToLogin)
      advanceUntilIdle()
      ensureAllEventsConsumed()
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun `Nav to bootstrap when typing and clicking confirm if not bootstrapped`() = runServerUrlTest {
    viewModel.navDestination.receiveAsFlow().test(timeout = TURBINE_TIMEOUT) {
      // Given we're currently not navigating, and the API returns that we're not bootstrapped
      advanceUntilIdle()
      ensureAllEventsConsumed()
      setBootstrapResponse(bootstrapped = false)

      // When
      viewModel.onSelectProtocol(EXAMPLE_URL.protocol)
      viewModel.onEnterUrl(EXAMPLE_URL.baseUrl)
      viewModel.onClickConfirm()

      // Then
      assertThatNextEmissionIsEqualTo(ToBootstrap)
      advanceUntilIdle()
      ensureAllEventsConsumed()
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun `Set initial parameters based on preferences`() = runServerUrlTest {
    // When
    advanceUntilIdle()

    // Then
    viewModel.protocol.test(timeout = TURBINE_TIMEOUT) {
      var protocol = awaitItem()
      while (protocol != EXAMPLE_URL.protocol) {
        protocol = awaitItem()
      }
    }
    viewModel.baseUrl.test(timeout = TURBINE_TIMEOUT) {
      assertThatNextEmission().isEqualTo(EXAMPLE_URL.baseUrl)
    }
  }

  @Test
  fun `Show error message if bootstrap request gives failure response`() = runServerUrlTest {
    viewModel.error.test(timeout = TURBINE_TIMEOUT) {
      // Given we're currently not navigating
      assertThatNextEmission().isNull()

      // and the API returns failure
      val reason = "SOMETHING BROKE"
      val body =
        """
        {
          "status": "error",
          "reason": "$reason"
        }
      """
          .trimIndent()
      mockEngine.clear()
      mockEngine += { respondJson(body, BadRequest) }

      // When
      viewModel.onSelectProtocol(EXAMPLE_URL.protocol)
      viewModel.onEnterUrl(EXAMPLE_URL.baseUrl)
      viewModel.onClickConfirm()

      // Then
      assertThatNextEmission()
        .isNotNull()
        .isInstanceOf<ServerUrlError.Failed>()
        .prop(ServerUrlError.Failed::message)
        .contains(reason)
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun `Show error message if bootstrap request fails`() = runServerUrlTest {
    viewModel.error.test(timeout = TURBINE_TIMEOUT) {
      // Given we're currently not navigating, and the API returns that we're not bootstrapped
      assertThatNextEmission().isNull()

      // and the API fails
      val reason = "SOMETHING BROKE"
      mockEngine.clear()
      mockEngine += { throw IOException(reason) }

      // When
      viewModel.onSelectProtocol(EXAMPLE_URL.protocol)
      viewModel.onEnterUrl(EXAMPLE_URL.baseUrl)
      viewModel.onClickConfirm()

      // Then
      assertThatNextEmission()
        .isNotNull()
        .isInstanceOf<ServerUrlError.Failed>()
        .prop(ServerUrlError.Failed::message)
        .contains(reason)
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun `Clear saved token if the confirmed URL is different from previously-saved`() =
    runServerUrlTest {
      appGraph.preferences.token.asFlow().test(timeout = TURBINE_TIMEOUT) {
        // Given no token initially saved
        assertThatNextEmission().isNull()

        // when we save a token and a URL
        val initialUrl = ServerUrl(Https, "website.com")
        appGraph.preferences.serverUrl.set(initialUrl)
        val token = Token("abc-123")
        appGraph.preferences.token.set(token)

        // then the token has been saved
        assertThatNextEmissionIsEqualTo(token)

        // when we enter a different url and click confirm
        val secondUrl = ServerUrl(Http, "some.other.website.com")
        assertThat(initialUrl).isNotEqualTo(secondUrl)
        viewModel.onSelectProtocol(secondUrl.protocol)
        viewModel.onEnterUrl(secondUrl.baseUrl)
        viewModel.onClickConfirm()

        // then the saved token is cleared
        assertThatNextEmission().isNull()
        cancelAndIgnoreRemainingEvents()
      }
    }

  @Test
  fun `Request local network permission before connecting`() = runServerUrlTest {
    viewModel.localNetworkPermissionRequests.receiveAsFlow().test(timeout = TURBINE_TIMEOUT) {
      // Given the permission is needed for this server
      advanceUntilIdle()
      localNetworkPermission.isMissing = true
      setBootstrapResponse(bootstrapped = true)

      // When
      viewModel.onSelectProtocol(EXAMPLE_URL.protocol)
      viewModel.onEnterUrl(EXAMPLE_URL.baseUrl)
      viewModel.onClickConfirm()

      // Then the permission is requested without connecting yet
      awaitItem()
      advanceUntilIdle()
      assertThat(mockEngine.requestHistory).isEmpty()
      cancelAndIgnoreRemainingEvents()
    }

    viewModel.navDestination.receiveAsFlow().test(timeout = TURBINE_TIMEOUT) {
      // When it's given
      localNetworkPermission.isMissing = false
      viewModel.onLocalNetworkPermissionResult(isGranted = true)

      // Then we connect
      assertThatNextEmissionIsEqualTo(ToLogin)
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun `Ignore permission result without a pending request`() = runServerUrlTest {
    // Given a new VM, e.g. after process death while the permission dialog was showing
    advanceUntilIdle()
    setBootstrapResponse(bootstrapped = true)

    // When the result arrives
    viewModel.onLocalNetworkPermissionResult(isGranted = true)
    advanceUntilIdle()

    // Then nothing connects
    assertThat(mockEngine.requestHistory).isEmpty()
    viewModel.isLoading.test(timeout = TURBINE_TIMEOUT) { assertThatNextEmission().isFalse() }
  }

  @Test
  fun `Clearing state drops an unanswered permission request`() = runServerUrlTest {
    // Given a permission request the UI hasn't received
    advanceUntilIdle()
    localNetworkPermission.isMissing = true
    setBootstrapResponse(bootstrapped = true)
    viewModel.onSelectProtocol(EXAMPLE_URL.protocol)
    viewModel.onEnterUrl(EXAMPLE_URL.baseUrl)
    viewModel.onClickConfirm()
    advanceUntilIdle()

    // When the screen leaves
    viewModel.clearState()

    // Then nothing is left to request, and a late result doesn't connect
    assertThat(viewModel.localNetworkPermissionRequests.tryReceive().isSuccess).isFalse()
    viewModel.onLocalNetworkPermissionResult(isGranted = true)
    advanceUntilIdle()
    assertThat(mockEngine.requestHistory).isEmpty()
  }

  @Test
  fun `Show local network error if connecting fails without the permission`() = runServerUrlTest {
    viewModel.error.test(timeout = TURBINE_TIMEOUT) {
      // Given the permission is needed but denied, and the connection fails
      assertThatNextEmission().isNull()
      localNetworkPermission.isMissing = true
      mockEngine.clear()
      mockEngine += { throw IOException("Timed out") }

      // When
      viewModel.onSelectProtocol(EXAMPLE_URL.protocol)
      viewModel.onEnterUrl(EXAMPLE_URL.baseUrl)
      viewModel.onClickConfirm()
      advanceUntilIdle()
      viewModel.onLocalNetworkPermissionResult(isGranted = false)

      // Then
      assertThatNextEmission().isEqualTo(LocalNetworkBlocked)
      assertThat(localNetworkPermission.requiredChecks).isEqualTo(1)
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun `Show certificate sheet when the certificate is refused`() = runServerUrlTest {
    viewModel.certificatePrompt.test(timeout = TURBINE_TIMEOUT) {
      // Given
      assertThatNextEmission().isNull()
      refuseCertificate(CERT)

      // When
      confirmExampleUrl()

      // Then
      assertThatNextEmissionIsEqualTo(
        CertificatePrompt(
          EXAMPLE_HOST,
          CERT,
          previous = null,
          isTrusting = false,
          isExpired = false,
        ),
      )
      assertThat(viewModel.error.value).isNull()
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun `Show the previously trusted certificate when it has changed`() = runServerUrlTest {
    viewModel.certificatePrompt.test(timeout = TURBINE_TIMEOUT) {
      // Given a different certificate was trusted before
      assertThatNextEmission().isNull()
      appGraph.trustedCertificates.trust(EXAMPLE_HOST, OLD_CERT)
      val previous = appGraph.trustedCertificates[EXAMPLE_HOST]
      refuseCertificate(CERT)

      // When
      confirmExampleUrl()

      // Then
      assertThatNextEmission().isNotNull().prop(CertificatePrompt::previous).isEqualTo(previous)
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun `Trusting the certificate saves it and connects again`() = runServerUrlTest {
    viewModel.navDestination.receiveAsFlow().test(timeout = TURBINE_TIMEOUT) {
      viewModel.certificatePrompt.test(timeout = TURBINE_TIMEOUT) {
        // Given the sheet is showing
        assertThatNextEmission().isNull()
        refuseCertificate(CERT)
        confirmExampleUrl()
        assertThatNextEmission().isNotNull()

        // When, with a spare response since choosing the server again also sends a request
        setBootstrapResponse(bootstrapped = true, count = 2)
        viewModel.onClickTrustCertificate()

        // Then it shows progress, then closes once connected
        assertThatNextEmission().isNotNull().prop(CertificatePrompt::isTrusting).isTrue()
        assertThatNextEmission().isNull()
        assertThat(viewModel.error.value).isNull()
        cancelAndIgnoreRemainingEvents()
      }

      assertThat(appGraph.trustedCertificates[EXAMPLE_HOST]?.info).isEqualTo(CERT)
      assertThatNextEmissionIsEqualTo(ToLogin)
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun `Dismissing the sheet shows a banner that reopens it`() = runServerUrlTest {
    viewModel.certificatePrompt.test(timeout = TURBINE_TIMEOUT) {
      // Given the sheet is showing
      assertThatNextEmission().isNull()
      refuseCertificate(CERT)
      confirmExampleUrl()
      assertThatNextEmission().isNotNull()

      // When
      viewModel.onDismissCertificate()

      // Then
      assertThatNextEmission().isNull()
      assertThat(viewModel.error.value).isEqualTo(ServerUrlError.UntrustedCertificate(EXAMPLE_HOST))

      // When
      viewModel.onClickViewCertificate()

      // Then
      assertThatNextEmission().isNotNull()
      assertThat(viewModel.error.value).isNull()
      cancelAndIgnoreRemainingEvents()
    }
  }

  // Like the trust manager does during a failed handshake
  private fun refuseCertificate(info: CertificateInfo) {
    mockEngine.clear()
    mockEngine += {
      appGraph.rejectedCertificates.record(EXAMPLE_HOST, info)
      throw IOException("Certificate refused")
    }
  }

  private fun confirmExampleUrl() {
    viewModel.onSelectProtocol(EXAMPLE_URL.protocol)
    viewModel.onEnterUrl(EXAMPLE_URL.baseUrl)
    viewModel.onClickConfirm()
  }

  private fun setBootstrapResponse(bootstrapped: Boolean, count: Int = 1) {
    val json =
      """
      {
          "status": "ok",
          "data": {
              "bootstrapped": $bootstrapped,
              "loginMethod": "password",
              "availableLoginMethods": [
                  {
                      "method": "password",
                      "active": 1,
                      "displayName": "Password"
                  }
              ],
              "multiuser": false
          }
      }
    """
        .trimIndent()
    mockEngine.clear()
    repeat(count) { mockEngine += { respondJson(json) } }
  }

  @DependencyGraph(AppScope::class)
  internal interface TestAppGraph : AppGraph {
    val runLevelController: RunLevelController
    val preferences: AppPreferences
    val trustedCertificates: TrustedCertificates
    val rejectedCertificates: RejectedCertificates
  }

  private class FakeLocalNetworkPermission : LocalNetworkPermission {
    var isMissing = false

    var requiredChecks = 0

    override fun isGranted(): Boolean = !isMissing

    override suspend fun isRequiredFor(url: ServerUrl): Boolean {
      requiredChecks++
      return true
    }

    override suspend fun isRequiredForHost(host: String): Boolean = true
  }

  @BindingContainer
  private class FakeLocalNetworkContainer(private val permission: LocalNetworkPermission) {
    @Provides fun permission(): LocalNetworkPermission = permission
  }

  @BindingContainer
  private class FakeApiCallRecorderContainer {
    @Provides fun recorder(): ApiCallRecorder = FakeApiCallRecorder(enabled = false)
  }

  private companion object {
    val EXAMPLE_URL = ServerUrl(Http, "website.com")
    val EXAMPLE_HOST = HostAndPort("website.com", 80)

    val CERT =
      CertificateInfo(
        fingerprint = CertificateFingerprint("AB".repeat(32)),
        subject = "website.com",
        issuer = "website.com",
        isSelfSigned = true,
        expiresAt = Instant.parse("2027-03-14T00:00:00Z"),
      )

    val OLD_CERT = CERT.copy(fingerprint = CertificateFingerprint("CD".repeat(32)))

    // Turbine's timeout is wall-clock. The first response parsed in a JVM loads Ktor and
    // serialization classes through Robolectric's instrumenting classloader, which can take
    // longer than the 3s default on CI. A retried test runs in a fresh JVM, so it always starts
    // cold
    val TURBINE_TIMEOUT = 15.seconds
  }
}

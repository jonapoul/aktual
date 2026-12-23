package aktual.di

import aktual.core.tls.RejectedCertificates
import aktual.core.tls.ServerTrustEvaluator
import aktual.core.tls.TrustedCertificates
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.darwin.ChallengeHandler
import io.ktor.client.engine.darwin.Darwin
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSURLAuthenticationMethodServerTrust
import platform.Foundation.NSURLCredential
import platform.Foundation.NSURLSessionAuthChallengeCancelAuthenticationChallenge
import platform.Foundation.NSURLSessionAuthChallengePerformDefaultHandling
import platform.Foundation.NSURLSessionAuthChallengeUseCredential
import platform.Foundation.credentialForTrust
import platform.Foundation.serverTrust

@BindingContainer
@ContributesTo(AppScope::class)
object HttpContainer {
  @Provides
  @SingleIn(AppScope::class)
  fun engine(trusted: TrustedCertificates, rejected: RejectedCertificates): HttpClientEngine =
    Darwin.create {
      handleChallenge(challengeHandler(ServerTrustEvaluator(trusted, rejected)))
    }

  @OptIn(ExperimentalForeignApi::class)
  private fun challengeHandler(evaluator: ServerTrustEvaluator): ChallengeHandler =
    { _, _, challenge, onResult ->
      val space = challenge.protectionSpace
      val trust = space.serverTrust
      if (space.authenticationMethod != NSURLAuthenticationMethodServerTrust || trust == null) {
        onResult(NSURLSessionAuthChallengePerformDefaultHandling, null)
      } else {
        when (evaluator.evaluate(trust, space.host, space.port.toInt())) {
          PlatformTrusted -> onResult(NSURLSessionAuthChallengePerformDefaultHandling, null)
          UserTrusted ->
            onResult(
              NSURLSessionAuthChallengeUseCredential,
              NSURLCredential.credentialForTrust(trust),
            )
          Rejected -> onResult(NSURLSessionAuthChallengeCancelAuthenticationChallenge, null)
        }
      }
    }
}

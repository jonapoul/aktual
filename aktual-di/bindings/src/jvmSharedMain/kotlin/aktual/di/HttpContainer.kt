package aktual.di

import aktual.core.tls.RejectedCertificates
import aktual.core.tls.TrustedCertificates
import aktual.core.tls.TrustingHostnameVerifier
import aktual.core.tls.TrustingTrustManager
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp
import java.security.KeyStore
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManagerFactory
import javax.net.ssl.X509TrustManager
import okhttp3.internal.tls.OkHostnameVerifier

@BindingContainer
@ContributesTo(AppScope::class)
object HttpContainer {
  @Provides
  @SingleIn(AppScope::class)
  fun engine(trusted: TrustedCertificates, rejected: RejectedCertificates): HttpClientEngine {
    val trustManager = TrustingTrustManager(platformTrustManager(), trusted, rejected)
    val sslContext = SSLContext.getInstance("TLS")
    sslContext.init(null, arrayOf(trustManager), null)
    return OkHttp.create {
      config {
        eventListenerFactory(NetworkEventLogger.Factory())
        sslSocketFactory(sslContext.socketFactory, trustManager)
        hostnameVerifier(TrustingHostnameVerifier(trusted, OkHostnameVerifier))
      }
    }
  }

  // On Android this follows network_security_config.xml
  private fun platformTrustManager(): X509TrustManager {
    val factory = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm())
    factory.init(null as KeyStore?)
    return factory.trustManagers.filterIsInstance<X509TrustManager>().single()
  }
}

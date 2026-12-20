package aktual.app.di

import aktual.api.buildKtorClient
import aktual.api.client.AktualClient
import aktual.api.client.ThemeClient
import aktual.api.model.account.FailureReason
import aktual.apilog.ApiCallRecorder
import aktual.core.l10n.StringLookup
import aktual.core.model.AktualJson
import aktual.core.model.BuildConfig
import aktual.core.utils.LocalNetworkPermission
import aktual.core.utils.LocalNetworkPrompt
import aktual.core.utils.TokenExpiredNotifier
import aktual.core.utils.runSuspendCatching
import aktual.di.AppScope
import aktual.prefs.AppPreferences
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpResponseValidator
import io.ktor.client.plugins.ResponseException
import kotlin.time.Clock
import kotlinx.serialization.Serializable

@BindingContainer
@ContributesTo(AppScope::class)
object ActualApiContainer {
  @Provides
  @SingleIn(AppScope::class)
  @AktualClient
  fun aktualClient(
    buildConfig: BuildConfig,
    engine: HttpClientEngine,
    recorder: ApiCallRecorder,
    clock: Clock,
    notifyTokenExpired: TokenExpiredNotifier,
    preferences: AppPreferences,
    localNetworkPermission: LocalNetworkPermission,
    localNetworkPrompt: LocalNetworkPrompt,
    strings: StringLookup,
  ): HttpClient =
    buildKtorClient(AktualJson, Actual, engine, recorder, clock, buildConfig.isDebug) {
      install(localNetworkPlugin(localNetworkPermission, localNetworkPrompt, strings))

      HttpResponseValidator {
        handleResponseExceptionWithRequest { exception, _ ->
          if (exception is ResponseException) {
            // Ignore failures: the body wasn't parseable as an error response
            runSuspendCatching {
              val isInvalidToken =
                exception.response.status == Unauthorized &&
                  exception.response.body<ErrorBody>().reason in INVALID_TOKEN_REASONS
              if (isInvalidToken && preferences.token.get() != null) {
                // Only for authenticated sessions. At login there's no stored token yet, so this
                // would clear the backstack while already on the login screen
                notifyTokenExpired()
              }
            }
          }
          throw exception
        }
      }
    }

  @Provides
  @ThemeClient
  fun themeClient(
    buildConfig: BuildConfig,
    engine: HttpClientEngine,
    recorder: ApiCallRecorder,
    clock: Clock,
  ): HttpClient = buildKtorClient(AktualJson, Theme, engine, recorder, clock, buildConfig.isDebug)
}

// See validateSession() in packages/sync-server/src/util/validate-user.ts upstream
private val INVALID_TOKEN_REASONS: Set<FailureReason> = setOf(TokenExpired, Unauthorized)

@Serializable private data class ErrorBody(val reason: FailureReason? = null)

package aktual.app.di

import aktual.api.buildKtorClient
import aktual.apilog.ApiCallRecorder
import aktual.core.model.BuildConfig
import aktual.di.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import github.api.GithubClient
import github.api.client.GithubJson
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import kotlin.time.Clock

@BindingContainer
@ContributesTo(AppScope::class)
object GithubApiContainer {
  @Provides
  @GithubClient
  @SingleIn(AppScope::class)
  fun client(
    buildConfig: BuildConfig,
    engine: HttpClientEngine,
    recorder: ApiCallRecorder,
    clock: Clock,
  ): HttpClient = buildKtorClient(GithubJson, GitHub, engine, recorder, clock, buildConfig.isDebug)
}

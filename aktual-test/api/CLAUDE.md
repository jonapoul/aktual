# aktual-test:api

Test utilities for HTTP-layer code. Two things:

1. **Generated response constants** - the `generateApiResponses` task (`GenerateApiResponsesTask` in build-logic) reads files under the top-level [`/api`](../../api/) directory and emits `*Responses` `object`s whose constants are the file contents as strings. It runs as a task, not in the build script, so editing a fixture doesn't invalidate the configuration cache.
1. **Mock HTTP helpers** - Ktor `MockEngine` utilities for test clients.

## Generated responses

The task produces one `*Responses` object per directory holding fixture files:

- `/api/actual/account/*.json` → `AccountResponses`
- `/api/actual/sync/*.json` → `SyncResponses`
- `/api/actual/{gocardless,simplefin,pluggyai,enablebanking}/*.json` → `GocardlessResponses` etc. (bank sync, one dir per server route prefix)
- `/api/actual/secret/*.json` → `SecretResponses` (bank sync provider credentials)
- `/api/actual/api-keys/*.json` → `ApiKeysResponses` (dashed directory names become PascalCase)
- `/api/actual/admin/*.json` → `AdminResponses` (user admin and budget access)
- `/api/github/*.json` → `GithubResponses`
- `/api/open-street-map/*.json` → `OpenStreetMapResponses`
- `/api/theme/*.{css,json}` → `ThemeResponses`

Filename → constant: `login-success.200.json` → `LOGIN_SUCCESS_200`. Files with `.rest` extension or `>100KB` are excluded.

**To add a fixture:** drop the file in the right `/api/` subdir - the constant appears on the next build.

## Helpers

- `MockEngine.kt` - `respondJson()`, `enqueueResponse()`, `clear()`, `latestRequest*()`.
- `MockEngineInterceptor.kt` - Burst `@InterceptTest` interceptors that own a queue engine and close it after each test. Use `CoMockEngineInterceptor` when tests call `runTest` directly (`fun test() = runTest { }`), and `MockEngineInterceptor` when they don't, including when `runTest` is inside a helper function. Burst fails the build on the wrong one, or if a class mixes both kinds.
- `TestHttpClient.kt` - `testHttpClient(engine)` wraps the real `buildKtorClient` config with a mock engine.
- `TestHttpContainer.kt` - Metro `@BindingContainer` providing a mock `HttpClientEngine` in test DI.
- `PrettyJson.kt` - `AktualJson` with pretty-print enabled.

## Usage

```kotlin
// in commonTestDependencies { implementation(project(":aktual-test:api")) }

val engine = MockEngine { respondJson(AccountResponses.LOGIN_SUCCESS_200) }
val client = testHttpClient(engine)

// or queue-based, as test class properties:
@InterceptTest val mockEngineInterceptor = CoMockEngineInterceptor()
private val mockEngine = mockEngineInterceptor.engine

mockEngine.enqueueResponse(SyncResponses.LIST_USER_FILES_SUCCESS_200)
```

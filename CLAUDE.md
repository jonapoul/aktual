# CLAUDE.md

Guidance for Claude Code when working in this repo.

## Project

Aktual is an **unofficial** Kotlin Multiplatform client for [Actual personal budgeting software](https://github.com/actualbudget/actual), targeting Android and Desktop (JVM). Pet project, unaffiliated with upstream.


## General

- **IMPORTANT**: After any architectural/structural change, grep `**/CLAUDE.md` for references that need updating (scopes, annotations, module paths, DI patterns). Don't wait to be asked.
- Limit visibility where possible: make a type `internal` unless another module uses it. Give injected classes (`@Inject`, `@AssistedInject`, `@Contributes*`) an `internal constructor` unless another module calls it, so their dependencies stay out of the public API. Metro still wires them across modules.
- Prefer `kotlinx.immutable` collections in the UI layer, not plain `List`/`Set`.
- Prefer `stateFlow.update { x }` over `stateFlow.value = x`.
- In coroutine code, catch failures with `runSuspendCatching { }` (`aktual-core:utils`), not `runCatching` or a hand-written `catch (e: CancellationException) { throw e }`. It rethrows cancellation and returns a `Result`: chain `.onFailure { }`, `.getOrElse { }`, `.getOrDefault(x)` and `.finally { }`. Pass a function reference when the block is a single call with no arguments (`runSuspendCatching(::load)`). If the block is longer than about 3 lines, move it into its own function. `.finally` doesn't run on cancellation, so use a real `try`/`finally` for cleanup that must always happen, like deleting temp files.
- To check for a failed network request, call `Throwable.isNetworkError()` (`aktual-core:utils`) instead of checking for an `IOException`. Ktor's and Okio's are the same class on the JVM but not on native targets. For file access, catch `okio.IOException`.
- The project compiles with `-Xcontext-sensitive-resolution` (CSR). Write enum entries, sealed subtypes and companion properties unqualified wherever the expected type is known (`takesRole(Admin)`, `state is Failure`, `when (role) { Admin -> 1 }`), and don't import the entry. Qualify only with no expected type (`val role = Role.Admin`, `listOf(Role.Admin)`), in constructor calls (`State.Failure("x")`), or when a type, function or imported property of the same name is in scope. The `RedundantQualifier` detekt rule flags the rest.
  - Since Kotlin 2.5, CSR also applies where the parameter type mentions the call's own type parameter (`get(key: DbMetadataKey<T>)`), but `RedundantQualifier` doesn't flag those. Existing code statically imports the companion key instead (`DbMetadataKey.Companion.BudgetName`).
  - Don't name new enum entries or sealed subtypes after Kotlin types (`Number`, `Any`, `Boolean`, `Error`).
  - Kotlin 2.5 no longer infers the element type of a list whose elements are all unqualified, e.g. `isEqualTo(listOf(Admin, Basic))`. Use the utilities from `aktual.test` instead: `isEqualToList(Admin, Basic)` for lists, `isEqualToSet(Admin, Basic)` for sets, or `isEqualToMap(Admin to 1, Basic to 2)` for maps.
- `Strings.xyz` (user-facing text) is generated from XML in `aktual-core:l10n` - add the string there and regenerate, don't hardcode. See [aktual-core/l10n](aktual-core/l10n/CLAUDE.md).
- Don't use `FontFamily.Monospace` (except log messages and stack traces) or ` · ` dot separators in UI text. See [aktual-core/ui](aktual-core/ui/CLAUDE.md) for the alternatives.
- Each image in `docs/img` comes from a `ReadmeScreenshots` desktop test in the screen's `ui` module, using `readmeScreenshot()` and the `Demo` names from `aktual-test:readme`. Only the `readmeScreenshots` task runs them, never `desktopTest`. When a change alters one of those screens, run `./scripts/readmeScreenshots.sh`, look at the images and commit them.
- When copying or porting third-party code or assets into the repo (fonts, icons, images, ported source) rather than adding a Gradle dependency, add an entry to `NonLibraryArtifacts` in `aktual-about/data/.../NonLibraryArtifacts.kt` so it shows on the licenses screen.
- Before using or adding an icon, check upstream Actual for an equivalent and prefer it over Material. See [aktual-core/icons](aktual-core/icons/CLAUDE.md).
- In tests, observe `Flow`/`StateFlow` emissions with Turbine (`flow.test { awaitItem() }`), not by reading `.value` or manual collectors.
- Put tests in `commonTest`. In modules with an android target they run on both targets. They also compile for iOS, so use Okio and `createTempDirectory()` (`aktual-test`) for files, and no commas in test names. Tests using MockK, Compose UI or JDK APIs go in `jvmSharedTest`, which runs on both targets too. Use a fake instead of MockK, like the shared ones in `aktual-test` (`FakeRunLevelController`, `FakeBudgetGraph`) and `aktual-test:api` (`FakeAccountApi`). MockK is only for JDK classes that need a mock. Use `androidHostTest` only for tests needing real Android behaviour (`Context`, `Bundle`, `Looper`, Compose UI), with `@RunWith(RobolectricTestRunner::class)`. Host tests run on plain JUnit otherwise, with Android stubs returning defaults (`isReturnDefaultValues`).
- Wrap comments at 100 columns including indent and `// ` (ktfmt's limit, not the 120 in `.editorconfig`). ktfmt splits long comment lines into short stubs instead of reflowing, so rewrap whole paragraphs yourself. Before ktfmt, `git diff -U0 origin/main -- '*.kt' '*.kts' | grep -E '^\+\s*//' | awk 'length > 101'` must print nothing.

## Build commands

```bash
# Compile (including test sources) for one module - default choice for module changes
./gradlew :[module]:compileAll

# Compile everything - prefer module-specific form where possible
./gradlew compileAll

# Compile only the shared code for iOS (works on Linux)
./gradlew compileIos

# Full build - very slow, don't run without asking
./gradlew build

# Build and launch apps
./gradlew :aktual-app:desktop:run
./scripts/run-android.sh     # install and launch debug build on all connected devices
./scripts/run-ios.sh         # install and launch debug build on a simulator (needs macOS)

# Tests - always module-specific. `./gradlew allTests` pegs the machine; don't run it.
# Never pass a bare `:module:test` - it's ambiguous for KMP modules. Use `testAll` (both
# targets), `testAndroidHostTest`, or `desktopTest`; run the `run-module-tests` skill to pick.
./gradlew :aktual-account:vm:testAll

# Formatting
./scripts/ktfmt.sh            # format files changed since origin/main
./scripts/ktfmt.sh check      # check-only
./scripts/ktfmt.sh --force    # all files

# Run a Gradle task on only the modules with changes since origin/main (pass another ref to compare against it,
# append --dry-run to preview, --force on detekt.sh/lint.sh/compile.sh to run on all modules). Work from any directory.
# A change to the root build file, .github/actions/ or build-logic/ runs all modules (see scripts/lib/.global-triggers).
# A libs.versions.toml change only runs the modules using the changed entries, unless build-logic uses them. Detekt
# uses the narrower scripts/lib/.global-triggers-detekt. Markdown changes are ignored.
./scripts/detekt.sh           # detektCheck on changed modules
./scripts/lint.sh             # lint on changed modules (quite heavy, don't run unless needed)
./scripts/compile.sh          # compileAll on changed modules
./scripts/test.sh             # testAll on changed modules

# Report l10n strings not referenced anywhere (CI runs this). Needs a fresh :aktual-core:l10n:catalog
./scripts/unusedStrings.sh

# Regenerate the README screenshots in docs/img (CI fails a PR that leaves them stale)
./scripts/readmeScreenshots.sh

# Dependency graph - rerun only when module deps change, then run the `redundant-module-links` skill
./gradlew atlasGenerate
```

Run `./scripts/detekt.sh` before opening a PR and fix what it reports. `lint.sh`, `test.sh` and `compile.sh` share the same change-detection logic (extracted into `scripts/lib/`). If it fails, it will output to `build/detekt/all-issues.txt`, so read that file for a list of all issues across the project.

## Architecture

Feature-based modular layout. Module list: `settings.gradle.kts`. Each top-level `aktual-*` directory is a module group. Features split into `domain` / `vm` / `ui` modules. Shared infra lives under `aktual-{core,api,di,logging,prefs,test,theme}`, third-party API clients under `github-api` and `openstreetmap-api`, and everything inside an open budget under `aktual-budget` (see [aktual-budget](aktual-budget/CLAUDE.md)).

### Layers
- **Domain** - pure Kotlin, no UI. Depends on core models, API clients, prefs.
- **VM** - Molecule's `launchMolecule` drives state; exposes `StateFlow`. Registered with `@ViewModelKey` + `@ContributesIntoMap(AppScope::class)`.
  - Every VM injects a `ViewModelContext` and passes it to its superclass: `ViewModel(viewModelContext.newScope())`. Never extend plain `ViewModel()`.
  - Tests pass `viewModelContext = viewModelContext` (the `TestScope.viewModelContext` helper in `aktual-test`) so the VM runs on the test scheduler. Use `unconfinedViewModelContext` instead when the test expects work to run eagerly, as it does on `Main.immediate` in the app. Don't use `Dispatchers.setMain`; the `SetMainDispatcher` detekt rule flags it. Compose UI tests pass `Default` (`ViewModelContext.Default`) instead, since the compose rule drives Main. Test graphs built with `TestCoroutineContainer` get one from its `contexts.main`.
- **UI** - stateless Compose. Retrieves VMs via `metroViewModel()`. Receives navigator instances (e.g. `BackNavigator`) from its `NavEntryContributor`.
- **Components** - optional `<feature>:components` module holding UI pieces that other features reuse (sheets, dialogs, badges, snackbars). A `ui` module must not depend on another feature's `ui` module; move the shared piece into `components` instead.

### Metro DI

Scopes: `AppScope` (app singletons), `ServerChosenScope` (after server URL is set), `LoggedInScope` (after authentication), `BudgetScope` (per-budget). All defined in `aktual-di:core`.

Graphs: All graphs implement `AktualGraph`. Hierarchy: `AppGraph` (root) → `ServerChosenGraph` → `LoggedInGraph`, plus `AppGraph` → `BudgetGraph`. `BudgetGraph` hangs off the app graph so budgets can open without a server, so it can't see server-chosen/logged-in bindings (see [aktual-budget](aktual-budget/CLAUDE.md)). Open run levels are still ordered app → server-chosen → logged-in → budget, and the VM factory merges every open level's VMs. Graph types live in `aktual-di:runlevel`.

Graph lifecycle hooks use Metro's `@OnGraphInit` / `@OnGraphClose` on functions of a `@ContributesTo(<Scope>::class) interface Lifecycle` nested in the class, taking the instance as a parameter, like `BudgetSyncImpl.Lifecycle`. Init hooks run while the graph is created, which for `AppScope` is on the main thread at app start, so launch slow work in the background. Closing a graph cancels its `CoroutineScope` (`AktualGraph.cancelCoroutineScope`) and closes its graph extensions.

Metro only sees contributions on a graph module's compile classpath, and silently drops ones that only arrive through another module's `implementation` dependency. PR CI runs `check<Compilation>MetroHiddenDependencies` for every compilation that builds a graph (both apps, `aktual-test:smoke`, and the `aktual-account:vm` and `aktual-budget:transactions:vm` tests), listed in the `assemble-*` jobs of `.github/workflows/pr.yml`. Add a new graph's compilation there, and fix a failure by declaring the module directly.

Each scope has its own `CoroutineScope`, cancelled when its graph closes. Inject `AppCoroutineScope` / `ServerChosenCoroutineScope` / `LoggedInCoroutineScope` / `BudgetCoroutineScope`, matching the lifetime the work should have. A plain `CoroutineScope` isn't bound, and the `InjectedRawCoroutineScope` detekt rule flags injecting one.

VMs are registered with `@ViewModelKey` + `@ContributesIntoMap(<Scope>::class)` where the scope is the narrowest graph that provides all the VM's dependencies (`AppScope` → `ServerChosenScope` → `LoggedInScope`, or `BudgetScope` for anything needing the open budget). Assisted VM factories use `@ManualViewModelAssistedFactoryKey` + `@ContributesIntoMap(<Scope>::class)` - copy the shape from an existing one.

### Navigation

See [aktual-app:nav](aktual-app/nav/CLAUDE.md).

## Creating a new feature module

1. Add `aktual-<feature>/{domain,vm,ui}` (or `aktual-budget/<feature>/...` for budget screens) and add each to the `include(...)` list in `settings.gradle.kts`.
1. Apply the right module plugin per layer - `aktual.module.kotlin` (domain), `aktual.module.viewmodel` (vm), `aktual.module.compose` (ui). See [build-logic](build-logic/CLAUDE.md) for what each plugin sets up.
1. Dependencies: UI → VM (api) → Domain (api) → core models. Any module can depend on core UI / L10n / logging.
1. Create a navigator + `NavKey` in `aktual-core:nav` (see `aktual-app/nav/CLAUDE.md`).
1. Implement `NavEntryContributor` in the `:ui` module with `@ContributesIntoSet(AppScope::class)` (or `BudgetNavEntryContributor` with `@ContributesIntoSet(BudgetScope::class)` for budget screens).
1. Add the `:ui` module to `aktual-app:ui-app/build.gradle.kts` (or `aktual-app:ui-budget/build.gradle.kts` for budget screens) so Metro finds contribution hints.

## Dependency helpers

Inside `kotlin { ... }`: `commonMainDependencies`, `desktopMainDependencies`, `androidMainDependencies`, `iosMainDependencies`, `androidHostTestDependencies`, `desktopTestDependencies`, `iosTestDependencies`. Use `api()` only for deps that leak into the public API.

Keep each dependency block sorted: all `api` lines before `implementation` lines, and within each group `libs.*` before `project(...)`, alphabetically. CI fails on unsorted blocks (`checkSortDependencies`); `./gradlew sortDependencies` fixes them.

## Multiplatform

KMP modules (`aktual.module.kotlin` and everything built on it) target android, the JVM (`desktop`) and iOS (`iosArm64`, `iosSimulatorArm64`), except `aktual-test:{compose,readme}`, which have no iOS targets. Don't make a shared module JVM-only: the build works, but in Android Studio a module with both targets can't see what a JVM-only dependency exposes through `api`, and a JVM-only module calling a library with a separate android artifact (e.g. the sqldelight androidx driver) crashes the app with `NoClassDefFoundError`. PR CI runs `:aktual-app:android:minifyReleaseWithR8` and `:aktual-app:desktop:proguardReleaseJars` when build files or dependencies change, which fail on missing classes.

Platform implementations (`@ContributesBinding` classes needing `Context`, desktop file paths, window state) live in the non-KMP `aktual-core:android` (`aktual.module.android`) and `aktual-core:jvm` (`aktual.module.jvm`), and the iOS-only `aktual-core:ios` (`aktual.module.ios`), which only the matching app module depends on. Android-only test helpers live in `aktual-test:android`.

iOS support is in progress (issue 167). `aktual-app:ios` has the app graph and `IosApp`, the entry point for Swift. The Swift app is in `aktual-app/ios/iosApp`, and XcodeGen makes its Xcode project from `project.yml`, so change that rather than the project. Its PR CI job launches the app in a simulator and uploads screenshots. All iOS code and its tests compile on Linux with `./gradlew compileIos`, which `compileAll` and PR CI include. Running the iOS tests needs macOS, where `testAll` includes them. In CI they only run daily on `main` (`ios-tests.yml`), since they take over an hour. Each `expect` needs an `iosMain` actual; ones nobody has written yet throw with "isn't supported on iOS yet". Keep JVM-only APIs out of `commonMain`: import `kotlin.jvm.JvmInline`, `kotlin.jvm.JvmName`, `okio.use` and `app.cash.sqldelight.db.use` explicitly, and avoid `synchronized`, `String.format`, `Math`, `javaClass`, `toSortedMap` and `toBigDecimal`.

Default new code to `commonMain`. Code that only needs JDK APIs (`java.text`, `java.math`, ...) goes in `jvmSharedMain`, which android and desktop compile. Reach for `androidMain` / `desktopMain` / `iosMain` only when truly platform-specific.

## Gotchas

- **Config cache + git versions**: use `gitVersionHash()` / `gitVersionCode()` / `gitVersionDate()` from `aktual.gradle`, not blueprint's: blueprint's build service runs git as soon as one is called, so every commit invalidates the configuration cache. Ours only run git when obtained, so pass them lazily to task inputs (as `aktual-app:di` does with `buildConfigField`). If a DSL needs a plain value (`.get()`), gate it on the `CI` env var with a fixed local fallback, like the Android and desktop app versions. Avoid other configuration-time inputs that change often too (reading files, listing directories); do that in a task instead.
- **Java version**: single source of truth is `.java-version` at repo root (read by `JavaVersionValueSource` and CI's `setup-java`). Don't hardcode it anywhere.
- **SDK**: min 28, target 37, compile 37.2 (`aktual.android.compileSdk` + `compileSdkMinor` in `gradle.properties`).
- **Desktop release** goes through Proguard - mapping at `aktual-app/desktop/build/outputs/mapping.txt`. Android goes through R8.
- **Cloud sessions**: `.claude/hooks/session-start.sh` (Claude Code on the web only) installs an Android SDK at `~/android-sdk`. The environment must allow `dl.google.com` and `maven-central.storage-download.googleapis.com` (the Maven Central mirror in `gradle/repositories.gradle.kts`, used since Central rate-limits CI and cloud sessions with 429s).
- **Android manifest lock**: `aktual-app/android` locks its merged manifest (`AndroidManifest.lock.yaml`) via the manifest-lock plugin with `failOnLockChange = true`, so adding/changing an Android dependency that touches the manifest (permissions, components) fails the build until the lock is regenerated. Run `./gradlew :aktual-app:android:androidManifestLock` to update it, then commit the change. The `ci` build type (the APK PR CI uploads) only exists when `-Paktual.android.ciBuildType` is passed, so it isn't part of the lock.

## Sub-CLAUDE.mds

- [aktual-app/desktop](aktual-app/desktop/CLAUDE.md) - building desktop releases
- [aktual-budget](aktual-budget/CLAUDE.md) - budget modules, `BudgetGraph`, `BudgetServer`, budget screens
- [aktual-app/nav](aktual-app/nav/CLAUDE.md) - navigation architecture
- [aktual-core/l10n](aktual-core/l10n/CLAUDE.md) - localization
- [aktual-core/icons](aktual-core/icons/CLAUDE.md) - custom + Material icons, country flags
- [aktual-core/ui](aktual-core/ui/CLAUDE.md) - `AktualTheme` tokens (colors, typography, text sizes, line heights, letter spacing), cards, buttons, loading shimmers
- [aktual-prefs](aktual-prefs/CLAUDE.md) - adding a new setting
- [api](api/CLAUDE.md) - response fixtures and `.rest` request files
- [aktual-test/api](aktual-test/api/CLAUDE.md) - test HTTP mocks + generated fixtures
- [aktual-test/smoke](aktual-test/smoke/CLAUDE.md) - VM DI smoke tests
- [aktual-budget/data/db](aktual-budget/data/db/CLAUDE.md) - database schema, migrations, adapters
- [build-logic](build-logic/CLAUDE.md) - convention plugins
- [detekt-rules](detekt-rules/CLAUDE.md) - custom detekt rules
- [.github/upstream-migration-tracker](.github/upstream-migration-tracker/CLAUDE.md) - daily upstream migration check and auto PR

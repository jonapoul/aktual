# build-logic

Gradle convention plugins that centralize build config. Included build - `settings.gradle.kts` applies `../repositories.gradle.kts` and registers the root version catalog.

## Plugin layers

**Module plugins** are the entry points that consumer `build.gradle.kts` files apply. They compose **convention plugins** (which should not be applied directly).

### Module plugins

| ID | What it sets up |
|----|-----------------|
| `aktual.module.kotlin` | KMP with the Android library, `desktop` JVM and iOS targets (no iOS in `aktual-test:{compose,readme}`), default hierarchy plus a `jvmShared` group over the first two, `compileIos` task (main and test sources), lint, Metro DI, Robolectric setup, coroutines, test deps (MockK in `jvmSharedTest`, android ones including `:aktual-test:android`) |
| `aktual.module.android` | `ModuleAndroidLibrary`: plain (non-KMP) Android library with lint, Robolectric unit tests and test deps. For android-only code like platform bindings |
| `aktual.module.compose` | `kotlin` + Compose compiler/resources + Material3 + compose test deps (including `compose.uiTest`), plus a `readmeScreenshots` task that runs the module's `ReadmeScreenshots` tests (which `desktopTest` skips) and writes into `docs/img` |
| `aktual.module.viewmodel` | `kotlin` + Compose compiler + Molecule + lifecycle-viewmodel + kotlinx-datetime, plus `aktual-test` for tests |
| `aktual.module.ios` | iOS-only (KMP with just the iOS targets, sources in `iosMain`/`iosTest`) + `compileIos` + style + test deps |
| `aktual.module.jvm` | JVM-only (no KMP, no Android) + style + test deps |

### Convention plugins (composed by module plugins)

- `ConventionKotlinBase` - warnings-as-errors, free compiler args like `-Xexpect-actual-classes`, `compileAll` task (includes `compileIos`), `lintAll` task (runs `lint` if the module has it, e.g. not in `aktual.module.jvm` modules, used by `scripts/lint.sh`), `resolveDependencies` task (downloads every resolvable configuration so CI's main job fills the Gradle cache PR jobs restore), Metro, buildconfig/lint workaround, sort-dependencies check
- `ConventionKotlinJvm` - toolchain via `.java-version`
- `ConventionCompose` - compiler plugin, metrics, stability
- `ConventionDi` - Metro with full binding-graph validation + hints + shrink unused
- `ConventionStyle` - detekt + licensee
- `ConventionDetekt` - only the type-resolution task per compilation runs: the per-source-set tasks are disabled, and the android ones only run when the module has `androidMain` / `androidHostTest` sources. Detekt has none for native, so `iosMain` and `iosTest` use their source set tasks. The detekt tasks are silent and never fail. `detektCheck` (`DetektReportTask`) merges their checkstyle reports, writes the deduplicated issues, grouped by rule, to the module's `build/detekt/issues.txt` and fails if there are any. `DetektSummaryService` (a shared build service) collects the issues of every `detektCheck` in the invocation, prints them once at the end of the build as clickable `file://` links and writes them to the root `build/detekt/all-issues.txt`. It needs `--continue` to cover modules after the first failure
- `ConventionLicensee` - Apache-2.0/MIT/BSD/EPL-1.0
- `ConventionSortDependencies` - checks dependency declarations are in canonical order via square/gradle-dependencies-sorter; run `./gradlew sortDependencies` to fix
- `ConventionTest` - Burst, `testAll` (includes the iOS simulator tests on macOS), Robolectric/MockK JVM args, `maxParallelForks` of a quarter of the CPU cores (1 to 4), test-retry (up to 2 retries on CI only, off after 10 failures)
- `ConventionTestDependencies`
- `ConventionIdea`
- `ConventionAtlas` - puts the module chart at `build/atlas/chart.svg` and points README chart links at GitHub Pages. Atlas itself writes the root `build/atlas/index.html` linking every chart

Helpers live in `aktual.gradle.dsl`:

- `TestLibraries.kt` - `testLibraries`/`androidTestLibraries`
- `OptIn.kt` - `optIn()`
- `CompileIos.kt` - `registerCompileIos()`, the `compileIos` task
- `AndroidCommon.kt` - `Lint.commonConfigure()`, `buildNamespace()` from Gradle path
- `Dependencies.kt` - `androidHostTestDependencies`, `iosMainDependencies`/`iosTestDependencies`, `desktopMainDependencies`/`desktopTestDependencies` (the JVM target is named `desktop`, so use these instead of blueprint's `jvmMain`/`jvmTest` helpers)

Also in `aktual.gradle`:

- `GitVersion.kt` - lazy `gitVersionHash()`/`gitVersionCode()`/`gitVersionDate()`, used instead of blueprint's (see the root CLAUDE.md gotcha)
- `GenerateApiResponsesTask` - generates the `*Responses` fixture constants for `aktual-test:api`

KClass-friendly wrappers:

- `ExtensionAware.kt` - `kotlin{}`
- `ExtensionContainer.kt` - `configure()`
- `PluginManager.kt` - `apply()`
- `TaskCollection.kt` - `withType()`

## Conventions

- Consumer `build.gradle.kts` files apply **module plugins**, never convention plugins directly.
- Use lazy Gradle APIs (`configureEach`, `named`, `withType`) - eager ones (`all`, `forEach`) break the configuration cache.
- Java version comes from `.java-version` at repo root. Don't hardcode it.
- Centralize new free compiler args and opt-ins in `ConventionKotlinBase`, not per-module.
- `compileAll` (registered by `ConventionKotlinBase`) is the preferred compile check.

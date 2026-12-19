plugins {
  alias(libs.plugins.agp.app) apply false
  alias(libs.plugins.agp.kmp) apply false
  alias(libs.plugins.androidCacheFix) apply false
  alias(libs.plugins.blueprint) apply false
  alias(libs.plugins.buildconfig) apply false
  alias(libs.plugins.burst) apply false
  alias(libs.plugins.catalog) apply false
  alias(libs.plugins.compose) apply false
  alias(libs.plugins.detekt) apply false
  alias(libs.plugins.kotlin.compose) apply false
  alias(libs.plugins.kotlin.jvm) apply false
  alias(libs.plugins.kotlin.multiplatform) apply false
  alias(libs.plugins.kotlin.serialization) apply false
  alias(libs.plugins.licensee) apply false
  alias(libs.plugins.manifestLock) apply false
  alias(libs.plugins.metro) apply false
  alias(libs.plugins.redacted) apply false
  alias(libs.plugins.sortDependencies) apply false
  alias(libs.plugins.sqldelight) apply false
  alias(libs.plugins.straitjacket) apply false
  alias(libs.plugins.testRetry) apply false
  alias(libs.plugins.wire) apply false

  id("aktual.convention.idea")
}

dependencyAnalysis {
  reporting { printBuildHealth(true) }

  structure {
    ignoreKtx(true)
    // Compose Multiplatform resolves to androidx.compose artifacts on android and desktop
    bundle("compose") {
      include("org\\.jetbrains\\.compose\\..*")
      include("androidx\\.compose\\..*")
      include("org\\.jetbrains\\.skiko:.*")
    }
    bundle("haze") { include("dev\\.chrisbanes\\.haze:.*") }
    bundle("kermit") { include("co\\.touchlab:kermit.*") }
    bundle("ktor") {
      include("io\\.ktor:.*")
      include("org\\.jetbrains\\.kotlinx:kotlinx-io-.*")
    }
    bundle("lifecycle") { include("(org\\.jetbrains\\.)?androidx\\.lifecycle:.*") }
    bundle("markdown") {
      include("com\\.mikepenz:multiplatform-markdown-renderer.*")
      include("org\\.jetbrains:markdown.*")
    }
    bundle("metro") { include("dev\\.zacsweers\\.metro:.*") }
    bundle("mockk") { include("io\\.mockk:.*") }
    bundle("navigation3") { include("(org\\.jetbrains\\.)?androidx\\.navigation3:.*") }
    bundle("robolectric") {
      include("org\\.robolectric:.*")
      include("com\\.google\\.guava:guava")
    }
    bundle("serialization") { include("org\\.jetbrains\\.kotlinx:kotlinx-serialization-.*") }
    bundle("sqlite") { include("androidx\\.sqlite:.*") }
  }

  issues {
    all {
      onAny { severity("fail") }

      // Only used by Compose hot reload
      ignoreSourceSet("desktopDev")

      // Added to every module by the convention plugins, so some modules won't use them
      val conventionDeps =
        arrayOf(
          libs.androidx.lifecycle.runtime.compose,
          libs.androidx.lifecycle.viewmodel.asProvider(),
          libs.androidx.lifecycle.viewmodel.compose,
          libs.androidx.lifecycle.viewmodel.savedstate,
          libs.androidx.poolingcontainer,
          libs.androidx.savedstate,
          libs.androidx.test.arch,
          libs.androidx.test.composeJunit4,
          libs.androidx.test.core,
          libs.androidx.test.espresso,
          libs.androidx.test.junit,
          libs.androidx.test.monitor,
          libs.androidx.test.runner,
          libs.assertk,
          libs.burst,
          libs.burstCoroutines,
          libs.compose.animation,
          libs.compose.foundation,
          libs.compose.material3,
          libs.compose.resources,
          libs.compose.runtime,
          libs.compose.ui,
          libs.compose.uiTest,
          libs.compose.uiToolingPreview,
          libs.compose.uiUtil,
          libs.kotlinx.coroutines.core,
          libs.kotlinx.coroutines.test,
          libs.kotlinx.datetime,
          libs.kotlinx.immutable,
          libs.metro.runtime,
          libs.metrox.viewmodel.asProvider(),
          libs.metrox.viewmodel.compose,
          libs.mockk,
          libs.molecule,
          libs.robolectric,
          libs.turbine,
        )

      // Also added by the convention plugins. The test helpers go in commonTest, even if only one
      // target uses them
      val conventionProjects =
        arrayOf(":aktual-logging", ":aktual-test", ":aktual-test:android", ":aktual-test:compose")

      // Added by the fallbackserializer plugin
      val fallbackSerializer = "dev.jonpoulton.fallbackserializer:runtime"

      onIncorrectConfiguration {
        exclude(*conventionDeps)
        exclude(*conventionProjects)
        exclude(fallbackSerializer)
        // Metro's generated public classes expose the scopes, but impl modules shouldn't leak them
        exclude(":aktual-di:core")
      }
      onRuntimeOnly {
        exclude(*conventionDeps)
        // aktual-test exposes JUnit to the modules testing with it
        exclude(libs.junit)
      }
      onUnusedDependencies {
        exclude(*conventionDeps)
        exclude(*conventionProjects)
        exclude(fallbackSerializer)
        // The gradle/robolectric folder that ModuleAndroidLibrary adds to pin the Robolectric SDK
        exclude("robolectric")
      }

      onUsedTransitiveDependencies {
        // The redundant-module-links skill handles project links instead, and removes the ones this
        // would add back
        excludeRegex(":.*")
        // What kotlin("test") resolves to on the JVM
        exclude("org.jetbrains.kotlin:kotlin-test-junit")
        // Nullability annotations that come with Kotlin and Java libraries
        exclude("org.jetbrains:annotations")
        exclude(libs.logcat)
      }
    }

    // ThemeResolver's public API uses ThemeId, a value class that compiles to a String, so DAGP
    // can't see it
    project(":aktual-theme") { onIncorrectConfiguration { exclude(":aktual-core:model") } }

    // jvmShared covers both targets, so commonMain is the same
    project(":aktual-di:bindings") { onIncorrectConfiguration { exclude(":aktual-core:tls") } }

    // Only exists to check the VM graphs, so its dependencies are all deliberate
    project(":aktual-test:smoke") { onAny { severity("ignore") } }

    // Metro only sees these VMs through this api chain
    project(":aktual-budget:navrail:ui") {
      onIncorrectConfiguration { exclude(":aktual-budget:navrail:vm", ":aktual-updates:vm") }
    }

    // These depend on modules only so Metro sees their contributions
    listOf(
        ":aktual-app:android",
        ":aktual-app:desktop",
        ":aktual-app:di",
        ":aktual-app:ui-app",
        ":aktual-app:ui-budget",
      )
      .forEach { path ->
        project(path) {
          onIncorrectConfiguration { severity("ignore") }
          onUnusedDependencies { severity("ignore") }
        }
      }
  }
}

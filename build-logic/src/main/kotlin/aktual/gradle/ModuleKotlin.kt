@file:Suppress("UnstableApiUsage")

package aktual.gradle

import aktual.gradle.dsl.androidTestLibraries
import aktual.gradle.dsl.apply
import aktual.gradle.dsl.buildNamespace
import aktual.gradle.dsl.commonConfigure
import aktual.gradle.dsl.configure
import aktual.gradle.dsl.kotlin
import aktual.gradle.dsl.testLibraries
import aktual.gradle.dsl.withType
import blueprint.core.get
import blueprint.core.intProperty
import blueprint.core.libs
import com.android.build.api.dsl.KotlinMultiplatformAndroidLibraryTarget
import com.android.build.gradle.LintPlugin
import com.android.build.gradle.api.KotlinMultiplatformAndroidPlugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.androidHostTestDependencies
import org.gradle.kotlin.dsl.commonMainDependencies
import org.gradle.kotlin.dsl.commonTestDependencies
import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.plugin.KotlinMultiplatformPluginWrapper
import org.jetbrains.kotlin.gradle.plugin.KotlinPlatformType.androidJvm
import org.jetbrains.kotlin.gradle.plugin.mpp.KotlinNativeTarget
import org.jetbrains.kotlin.gradle.plugin.mpp.TestExecutable
import org.jetbrains.kotlin.gradle.targets.native.tasks.KotlinNativeTest

class ModuleKotlin : ProjectPlugin {
  @OptIn(ExperimentalKotlinGradlePluginApi::class)
  override fun Project.applyTo() {
    with(pluginManager) {
      apply(KotlinMultiplatformPluginWrapper::class)
      apply(KotlinMultiplatformAndroidPlugin::class)
      apply(LintPlugin::class)
      apply(ConventionKotlinBase::class)
      apply(ConventionIdea::class)
      apply(ConventionStyle::class)
      apply(ConventionTest::class)
    }

    // Both iOS targets compile the same sources, so one is enough to check them. Works on Linux
    tasks.register("compileIos") { t ->
      t.dependsOn(provider { tasks.names.filter { it == "compileKotlinIosArm64" } })
    }

    kotlin {
      applyDefaultHierarchyTemplate {
        common {
          group("jvmShared") {
            withJvm()
            withCompilations { it.platformType == androidJvm }
          }
        }
      }

      jvm("desktop")

      // The test helpers still use JVM APIs, see #167
      if (!path.startsWith(":aktual-test")) {
        listOf(iosArm64(), iosSimulatorArm64()).forEach { disableTests(it) }
      }

      extensions.configure(KotlinMultiplatformAndroidLibraryTarget::class) {
        namespace = buildNamespace()
        minSdk = providers.intProperty("aktual.android.minSdk").get()
        compileSdk { fromProperties(providers) }
        packaging.resources.excludes.add("META-INF/*")
        lint.commonConfigure(this@applyTo)
        withHostTest {
          // For Robolectric
          isIncludeAndroidResources = true

          // Android stubs return defaults instead of throwing, for tests not using Robolectric
          isReturnDefaultValues = true
        }
      }

      // Pin Robolectric to a supported SDK via a shared robolectric.properties on the
      // androidHostTest classpath (see gradle/robolectric/robolectric.properties)
      sourceSets.named("androidHostTest") { ss ->
        ss.resources.srcDir(rootProject.isolated.projectDirectory.dir("gradle/robolectric"))
      }

      compilerOptions {
        freeCompilerArgs.addAll("-opt-in=kotlinx.coroutines.ExperimentalCoroutinesApi")
      }

      commonMainDependencies {
        implementation(libs["kotlinx.coroutines.core"])
      }

      commonTestDependencies {
        implementation(kotlin("test"))
        testLibraries.forEach { lib -> implementation(lib) }
      }

      androidHostTestDependencies {
        androidTestLibraries.forEach(::implementation)
        implementation(project(":aktual-test:android"))
      }
    }
  }

  // The tests use MockK and helpers from aktual-test, which have no iOS artifacts. Empties their
  // classpath too, because "build" and "allTests" resolve it even for disabled tasks
  private fun Project.disableTests(target: KotlinNativeTarget) {
    target.compilations.named("test") { c ->
      c.compileTaskProvider.configure { it.enabled = false }
      configurations.named(c.compileDependencyConfigurationName) {
        it.exclude(mapOf("group" to "*", "module" to "*"))
      }
    }
    target.binaries.configureEach { b ->
      if (b is TestExecutable) b.linkTaskProvider.configure { it.enabled = false }
    }
    tasks.withType(KotlinNativeTest::class).configureEach { t -> t.enabled = false }
  }
}

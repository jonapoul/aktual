@file:Suppress("UnstableApiUsage")

package aktual.gradle

import aktual.gradle.dsl.androidTestLibraries
import aktual.gradle.dsl.apply
import aktual.gradle.dsl.buildNamespace
import aktual.gradle.dsl.commonConfigure
import aktual.gradle.dsl.configure
import aktual.gradle.dsl.jvmTestLibraries
import aktual.gradle.dsl.kotlin
import aktual.gradle.dsl.testLibraries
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
      t.dependsOn(tasks.matching { it.name in IOS_COMPILE_TASKS })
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

      if (path !in JVM_ONLY_TEST_MODULES) {
        iosArm64()
        iosSimulatorArm64()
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

      sourceSets.named("jvmSharedTest") { ss ->
        ss.dependencies { jvmTestLibraries.forEach { lib -> implementation(lib) } }
      }

      androidHostTestDependencies {
        androidTestLibraries.forEach(::implementation)
        implementation(project(":aktual-test:android"))
      }
    }
  }

  private companion object {
    val IOS_COMPILE_TASKS = setOf("compileKotlinIosArm64", "compileTestKotlinIosArm64")

    // - readme: permanent, it only renders desktop screenshots
    // - smoke: temporary, until there's an iOS app graph to test (issue 167)
    // - compose: until its helpers and the UI tests stop using Compose's JUnit4 rule, which has no
    //   iOS version
    val JVM_ONLY_TEST_MODULES =
      setOf(":aktual-test:compose", ":aktual-test:readme", ":aktual-test:smoke")
  }
}

package aktual.gradle

import aktual.gradle.dsl.apply
import aktual.gradle.dsl.kotlin
import aktual.gradle.dsl.registerCompileIos
import aktual.gradle.dsl.testLibraries
import org.gradle.api.Project
import org.jetbrains.kotlin.gradle.plugin.KotlinMultiplatformPluginWrapper

/** For code only iOS uses, like platform bindings and the app. Sources go in iosMain. */
class ModuleIos : ProjectPlugin {
  override fun Project.applyTo() {
    with(pluginManager) {
      apply(KotlinMultiplatformPluginWrapper::class)
      apply(ConventionKotlinBase::class)
      apply(ConventionIdea::class)
      apply(ConventionStyle::class)
      apply(ConventionTest::class)
    }

    registerCompileIos()

    kotlin {
      applyDefaultHierarchyTemplate()
      iosArm64()
      iosSimulatorArm64()

      sourceSets.named("commonTest") { ss ->
        ss.dependencies {
          implementation(kotlin("test"))
          testLibraries.forEach { lib -> implementation(lib) }
        }
      }
    }
  }
}

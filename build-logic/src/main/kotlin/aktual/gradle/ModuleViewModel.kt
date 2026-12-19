package aktual.gradle

import aktual.gradle.dsl.apply
import aktual.gradle.dsl.kotlin
import blueprint.core.get
import blueprint.core.libs
import org.gradle.api.Project
import org.gradle.kotlin.dsl.commonMainDependencies
import org.gradle.kotlin.dsl.commonTestDependencies

class ModuleViewModel : ProjectPlugin {
  override fun Project.applyTo() {
    with(pluginManager) {
      apply(ModuleKotlin::class)
      apply(ConventionCompose::class)
    }

    kotlin {
      commonMainDependencies {
        api(libs["androidx.lifecycle.viewmodel"])
        api(libs["androidx.lifecycle.viewmodel.savedstate"])
        api(libs["kotlinx.coroutines.core"])
        api(libs["kotlinx.immutable"])
        api(libs["metrox.viewmodel"])
        api(project(":aktual-di:core"))
        implementation(libs["androidx.savedstate"])
        implementation(libs["compose.runtime"])
        implementation(libs["kotlinx.datetime"])
        implementation(libs["molecule"])
        implementation(project(":aktual-logging"))
      }

      commonTestDependencies {
        implementation(project(":aktual-test"))
      }
    }
  }
}

package aktual.gradle

import aktual.gradle.dsl.apply
import aktual.gradle.dsl.configure
import aktual.gradle.dsl.kotlin
import blueprint.core.get
import blueprint.core.libs
import dev.zacsweers.metro.gradle.MetroGradleSubplugin
import dev.zacsweers.metro.gradle.MetroPluginExtension
import dev.zacsweers.metro.gradle.RequiresIdeSupport
import org.gradle.api.Project
import org.gradle.kotlin.dsl.commonMainDependencies
import org.gradle.kotlin.dsl.optIn

class ConventionDi : ProjectPlugin {
  override fun Project.applyTo() {
    pluginManager.apply(MetroGradleSubplugin::class)

    extensions.configure(MetroPluginExtension::class) {
      enableKotlinVersionCompatibilityChecks.set(true)
      @OptIn(RequiresIdeSupport::class) generateAssistedFactories.set(true)
      generateContributionHints.set(true)
      warnOnInjectAnnotationPlacement.set(true)
    }

    pluginManager.withPlugin("org.jetbrains.kotlin.multiplatform") {
      optIn("dev.zacsweers.metro.ExperimentalMetroApi")
      kotlin {
        commonMainDependencies {
          api(libs["metro.runtime"])
        }
      }
    }
  }
}

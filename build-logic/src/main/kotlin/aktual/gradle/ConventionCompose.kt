@file:Suppress("UnstableApiUsage")

package aktual.gradle

import aktual.gradle.dsl.apply
import aktual.gradle.dsl.configure
import aktual.gradle.dsl.kotlin
import blueprint.core.get
import blueprint.core.libs
import com.android.build.api.dsl.CommonExtension
import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.invoke
import org.jetbrains.compose.ComposeExtension
import org.jetbrains.compose.ComposePlugin
import org.jetbrains.compose.resources.ResourcesExtension
import org.jetbrains.kotlin.compose.compiler.gradle.ComposeCompilerGradlePluginExtension
import org.jetbrains.kotlin.compose.compiler.gradle.ComposeCompilerGradleSubplugin
import org.jetbrains.kotlin.gradle.plugin.KotlinPlatformType

class ConventionCompose : ProjectPlugin {
  override fun Project.applyTo() {
    with(pluginManager) {
      apply(ConventionKotlinBase::class)
      apply(ComposeCompilerGradleSubplugin::class)
      apply(ComposePlugin::class)
    }

    pluginManager.withPlugin("com.android.base") {
      extensions.configure(CommonExtension::class) { buildFeatures.compose = true }
    }

    val metricReportDir = project.layout.buildDirectory.dir("compose_metrics")
    val stabilityFile = rootProject.isolated.projectDirectory.file("config/compose-stability.conf")

    extensions.configure(ComposeCompilerGradlePluginExtension::class) {
      metricsDestination.set(metricReportDir)
      reportsDestination.set(metricReportDir)
      stabilityConfigurationFiles.add(stabilityFile)

      targetKotlinPlatforms.addAll(
        KotlinPlatformType.common,
        KotlinPlatformType.jvm,
        KotlinPlatformType.androidJvm,
        KotlinPlatformType.native,
      )
    }

    extensions.configure(ComposeExtension::class) {
      extensions.configure(ResourcesExtension::class) { generateResClass = never }
    }

    pluginManager.withPlugin("com.android.kotlin.multiplatform.library") {
      dependencies { "androidRuntimeClasspath"(libs["compose.uiTooling"]) }
    }

    pluginManager.withPlugin("org.jetbrains.kotlin.multiplatform") {
      kotlin {
        // iOS-only modules have no desktop target
        sourceSets
          .matching { it.name == "desktopMain" }
          .configureEach { ss ->
            ss.dependencies {
              implementation(libs["compose.foundation"])
              implementation(libs["compose.ui"])
            }
          }
      }
    }
  }
}

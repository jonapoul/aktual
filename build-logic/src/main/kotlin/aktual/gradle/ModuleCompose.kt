@file:Suppress("UnstableApiUsage")

package aktual.gradle

import aktual.gradle.dsl.apply
import aktual.gradle.dsl.composeLibraries
import aktual.gradle.dsl.kotlin
import blueprint.core.get
import blueprint.core.libs
import org.gradle.api.Project
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.androidHostTestDependencies
import org.gradle.kotlin.dsl.androidMainDependencies
import org.gradle.kotlin.dsl.commonMainDependencies
import org.gradle.kotlin.dsl.commonTestDependencies
import org.gradle.language.base.plugins.LifecycleBasePlugin.VERIFICATION_GROUP

class ModuleCompose : ProjectPlugin {
  override fun Project.applyTo() {
    with(pluginManager) {
      apply(ModuleKotlin::class)
      apply(ConventionCompose::class)
    }

    kotlin {
      sourceSets.configureEach { ss ->
        if (ss.name.endsWith("Test")) {
          ss.languageSettings.optIn("androidx.compose.ui.test.ExperimentalTestApi")
        }
      }

      commonMainDependencies {
        api(libs["compose.runtime"])
        composeLibraries.forEach { implementation(it) }
      }

      commonTestDependencies {
        implementation(project(":aktual-test"))

        if (project.path != ":aktual-test:compose") {
          implementation(project(":aktual-test:compose"))
        }
      }

      androidMainDependencies {
        implementation(libs["androidx.poolingcontainer"])
      }

      androidHostTestDependencies {
        implementation(libs["androidx.test.composeJunit4"])
        implementation(libs["androidx.test.espresso"])
      }
    }

    registerScreenshotTasks()
  }

  // Screenshot tests only run through their own tasks, which write into the repo: README images
  // into docs/img, preview images into the root build dir for CI to compare against main
  private fun Project.registerScreenshotTasks() {
    val readmePattern = "*.ReadmeScreenshots"
    val previewPattern = "*.PreviewScreenshots"

    val desktopTest = tasks.named("desktopTest", Test::class.java)
    desktopTest.configure { t ->
      t.filter.excludeTestsMatching(readmePattern)
      t.filter.excludeTestsMatching(previewPattern)
      t.filter.isFailOnNoMatchingTests = false
    }

    registerScreenshotTask(
      name = "readmeScreenshots",
      description = "Renders this module's README screenshots into docs/img",
      pattern = readmePattern,
      outputProperty = "aktual.readme.dir",
      outputDir = rootProject.isolated.projectDirectory.dir("docs/img").asFile.absolutePath,
    )

    registerScreenshotTask(
      name = "previewScreenshots",
      description = "Renders this module's previews into build/preview-screenshots",
      pattern = previewPattern,
      outputProperty = "aktual.previews.dir",
      outputDir =
        rootProject.isolated.projectDirectory
          .dir("build/preview-screenshots/${path.removePrefix(":").replace(':', '/')}")
          .asFile
          .absolutePath,
    )
  }

  private fun Project.registerScreenshotTask(
    name: String,
    description: String,
    pattern: String,
    outputProperty: String,
    outputDir: String,
  ) {
    val desktopTest = tasks.named("desktopTest", Test::class.java)
    tasks.register(name, Test::class.java) { t ->
      t.group = VERIFICATION_GROUP
      t.description = description
      t.testClassesDirs = desktopTest.get().testClassesDirs
      t.classpath = desktopTest.get().classpath
      t.filter.includeTestsMatching(pattern)
      t.filter.isFailOnNoMatchingTests = false
      t.systemProperty(outputProperty, outputDir)
      t.outputs.upToDateWhen { false }
    }
  }
}

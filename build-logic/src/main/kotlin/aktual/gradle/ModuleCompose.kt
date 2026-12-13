@file:Suppress("UnstableApiUsage")

package aktual.gradle

import aktual.gradle.dsl.apply
import aktual.gradle.dsl.composeLibraries
import aktual.gradle.dsl.kotlin
import blueprint.core.get
import blueprint.core.libs
import org.gradle.api.Project
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.androidHostTestDependencies
import org.gradle.kotlin.dsl.androidMainDependencies
import org.gradle.kotlin.dsl.commonMainDependencies
import org.gradle.kotlin.dsl.commonTestDependencies
import org.gradle.language.base.plugins.LifecycleBasePlugin.VERIFICATION_GROUP
import org.gradle.process.CommandLineArgumentProvider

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

  // Screenshot tests only run through their own tasks. README images go into docs/img in the repo.
  // Preview images go into this module's build dir, cached, so only modules with changes render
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
    ) { t ->
      t.systemProperty(
        "aktual.readme.dir",
        rootProject.isolated.projectDirectory.dir("docs/img").asFile.absolutePath,
      )
      t.outputs.upToDateWhen { false }
    }

    registerScreenshotTask(
      name = "previewScreenshots",
      description = "Renders this module's previews into build/preview-screenshots",
      pattern = previewPattern,
    ) { t ->
      val outputDir = objects.directoryProperty()
      outputDir.set(layout.buildDirectory.dir("preview-screenshots"))
      t.jvmArgumentProviders.add(OutputDirArgument("aktual.previews.dir", outputDir))
    }
  }

  private fun Project.registerScreenshotTask(
    name: String,
    description: String,
    pattern: String,
    configure: (Test) -> Unit,
  ) {
    val desktopTest = tasks.named("desktopTest", Test::class.java)
    tasks.register(name, Test::class.java) { t ->
      t.group = VERIFICATION_GROUP
      t.description = description
      t.testClassesDirs = desktopTest.get().testClassesDirs
      t.classpath = desktopTest.get().classpath
      t.filter.includeTestsMatching(pattern)
      t.filter.isFailOnNoMatchingTests = false
      configure(t)
    }
  }

  // Passes the dir as a system property without its absolute path becoming a cache key input
  private class OutputDirArgument(
    @get:Input val property: String,
    @get:OutputDirectory val dir: DirectoryProperty,
  ) : CommandLineArgumentProvider {
    override fun asArguments(): List<String> =
      listOf("-D$property=${dir.get().asFile.absolutePath}")
  }
}

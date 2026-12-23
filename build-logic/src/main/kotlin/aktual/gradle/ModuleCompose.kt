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
        if (ss.name in UI_TEST_SOURCE_SETS) {
          ss.languageSettings.optIn("androidx.compose.ui.test.ExperimentalTestApi")
        }
      }

      commonMainDependencies {
        api(libs["compose.animation"])
        api(libs["compose.runtime"])
        api(libs["metrox.viewmodel.compose"])
        composeLibraries.forEach { implementation(it) }
      }

      commonTestDependencies {
        implementation(project(":aktual-test"))
      }

      sourceSets.named("jvmSharedTest") { ss ->
        ss.dependencies {
          implementation(libs["compose.uiTest"])
          if (project.path != ":aktual-test:compose") {
            implementation(project(":aktual-test:compose"))
          }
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

    registerReadmeScreenshots()
  }

  // README screenshot tests only run through their own task, which writes into docs/img
  private fun Project.registerReadmeScreenshots() {
    val pattern = "*.ReadmeScreenshots"
    val outputDir = rootProject.isolated.projectDirectory.dir("docs/img").asFile.absolutePath

    val desktopTest = tasks.named("desktopTest", Test::class.java)
    desktopTest.configure { t ->
      t.filter.excludeTestsMatching(pattern)
      t.filter.isFailOnNoMatchingTests = false
    }

    tasks.register("readmeScreenshots", Test::class.java) { t ->
      t.group = VERIFICATION_GROUP
      t.description = "Renders this module's README screenshots into docs/img"
      t.testClassesDirs = desktopTest.get().testClassesDirs
      t.classpath = desktopTest.get().classpath
      t.filter.includeTestsMatching(pattern)
      t.filter.isFailOnNoMatchingTests = false
      t.systemProperty("aktual.readme.dir", outputDir)
      t.outputs.upToDateWhen { false }
    }
  }

  private companion object {
    // The compose test library has no iOS setup here, so commonTest can't see it
    val UI_TEST_SOURCE_SETS = setOf("jvmSharedTest", "desktopTest", "androidHostTest")
  }
}

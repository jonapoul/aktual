package aktual.gradle

import aktual.gradle.dsl.apply
import aktual.gradle.dsl.configure
import aktual.gradle.dsl.withType
import com.android.build.gradle.internal.lint.AndroidLintAnalysisTask
import com.android.build.gradle.internal.lint.LintModelWriterTask
import com.github.gmazzo.buildconfig.BuildConfigTask
import org.gradle.api.Project
import org.gradle.api.artifacts.component.ModuleComponentIdentifier
import org.gradle.api.tasks.PathSensitivity
import org.jetbrains.kotlin.gradle.dsl.HasConfigurableKotlinCompilerOptions
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

class ConventionKotlinBase : ProjectPlugin {
  override fun Project.applyTo() {
    with(pluginManager) {
      apply(ConventionAtlas::class)
      apply(ConventionDi::class)
      apply(ConventionStraitjacket::class)
      apply(ConventionSortDependencies::class)
    }

    extensions.configure(HasConfigurableKotlinCompilerOptions::class) {
      compilerOptions {
        allWarningsAsErrors.set(true)
        freeCompilerArgs.addAll(FREE_COMPILER_ARGS)
      }
    }

    val compileTasks = tasks.withType(KotlinCompile::class)
    tasks.register("compileAll") { t -> t.dependsOn(compileTasks) }

    // AGP creates configurations while creating tasks, when the task can't be configured
    val allDependencies = objects.fileCollection()
    configurations
      // AGP still changes its lint copies of the classpaths after configuration
      .matching { !it.name.endsWith("ForLint") }
      .configureEach { config ->
        allDependencies.from(
          provider {
            if (config.isCanBeResolved) {
              config.incoming
                .artifactView { v ->
                  v.lenient(true)
                  // Only external dependencies, not this build's own outputs
                  v.componentFilter { it is ModuleComponentIdentifier }
                }
                .files
            } else {
              files()
            }
          },
        )
      }

    tasks.register("resolveDependencies", ResolveDependenciesTask::class.java) { t ->
      t.dependencies.from(allDependencies)
    }

    // Plain JVM modules have no lint task, this lets scripts run lint on any module
    tasks.register("lintAll") { t ->
      t.dependsOn(provider { tasks.names.filter { it == "lint" } })
    }

    // Lint's partial results hold offsets into the version catalog without tracking it as an input,
    // so a stale cached analysis crashes the report task once the catalog changes
    val versionCatalog = rootProject.isolated.projectDirectory.file("gradle/libs.versions.toml")
    tasks.withType(AndroidLintAnalysisTask::class).configureEach { t ->
      t.inputs
        .file(versionCatalog)
        .withPropertyName("versionCatalog")
        .withPathSensitivity(PathSensitivity.NONE)
    }

    pluginManager.withPlugin("com.github.gmazzo.buildconfig") {
      // Needed because of awkwardness with buildconfig in combo with android lint, see:
      //   - https://github.com/gmazzo/gradle-buildconfig-plugin/issues/342
      //   - https://github.com/gmazzo/gradle-buildconfig-plugin/issues/67#issuecomment-1858603989
      val buildConfig = tasks.withType(BuildConfigTask::class)
      tasks.withType(AndroidLintAnalysisTask::class).configureEach { t ->
        t.mustRunAfter(buildConfig)
      }
      tasks.withType(LintModelWriterTask::class).configureEach { t ->
        t.mustRunAfter(buildConfig)
      }
    }
  }

  private companion object {
    val FREE_COMPILER_ARGS =
      listOf(
        "-Xcollection-literals", // https://kotlinlang.org/docs/whatsnew24.html#support-for-collection-literals
        "-Xcontext-sensitive-resolution", // https://kotlinlang.org/docs/whatsnew22.html#preview-of-context-sensitive-resolution
        "-Xexpect-actual-classes",
        "-Xfull-value-classes", // https://kotlinlang.org/docs/whatsnew25.html#full-value-classes
        "-Xwarning-level=RETURN_VALUE_NOT_USED:disabled",
        "-Xwarning-level=RETURN_VALUE_NOT_USED_COERCION:disabled",
        "-opt-in=kotlin.RequiresOptIn",
        "-opt-in=kotlin.contracts.ExperimentalContracts",
        "-opt-in=kotlin.coroutines.ExperimentalStdlibCoroutineSupportApi",
      )
  }
}

package aktual.gradle

import org.gradle.api.DefaultTask
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault

// Downloads every dependency of a module, so CI's main branch can fill the Gradle cache that PR
// jobs restore from
@DisableCachingByDefault(because = "Only downloads dependencies")
abstract class ResolveDependenciesTask : DefaultTask() {
  init {
    group = "build setup"
    description = "Downloads the dependencies of every resolvable configuration"
  }

  @get:InputFiles
  @get:PathSensitive(PathSensitivity.NONE)
  abstract val dependencies: ConfigurableFileCollection

  @TaskAction
  fun run() {
    logger.info("Resolved ${dependencies.files.size} files")
  }
}

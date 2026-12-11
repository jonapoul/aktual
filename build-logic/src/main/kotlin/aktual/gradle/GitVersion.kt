package aktual.gradle

import java.io.ByteArrayOutputStream
import java.time.Instant
import java.time.ZoneOffset
import java.util.Locale
import javax.inject.Inject
import org.gradle.api.Project
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Provider
import org.gradle.api.provider.ValueSource
import org.gradle.api.provider.ValueSourceParameters
import org.gradle.process.ExecOperations

// Like blueprint's versions, but without its build service: creating that runs git straight away,
// which makes every commit invalidate the configuration cache. These only run git when obtained,
// so passing them to a task input defers git to execution time

fun Project.gitVersionHash(): Provider<String> =
  providers.of(GitVersionHashValueSource::class.java) { spec ->
    spec.parameters.workingDir.set(layout.projectDirectory)
  }

fun Project.gitVersionCode(): Provider<Int> =
  providers.of(GitVersionCodeValueSource::class.java) { spec ->
    spec.parameters.workingDir.set(layout.projectDirectory)
  }

fun Project.gitVersionDate(): Provider<String> =
  gitVersionCode().map { seconds ->
    val date = Instant.ofEpochSecond(seconds.toLong()).atZone(ZoneOffset.UTC).toLocalDate()
    "%04d.%02d.%02d".format(Locale.ROOT, date.year, date.monthValue, date.dayOfMonth)
  }

interface GitValueSourceParameters : ValueSourceParameters {
  val workingDir: DirectoryProperty
}

abstract class GitVersionHashValueSource : ValueSource<String, GitValueSourceParameters> {
  @get:Inject abstract val execOperations: ExecOperations

  override fun obtain(): String = git(execOperations, parameters, "rev-parse", "HEAD")
}

abstract class GitVersionCodeValueSource : ValueSource<Int, GitValueSourceParameters> {
  @get:Inject abstract val execOperations: ExecOperations

  override fun obtain(): Int {
    val result = git(execOperations, parameters, "show", "-s", "--format=%ct")
    return requireNotNull(result.toIntOrNull()) { "Expected integer output, got $result" }
  }
}

private fun git(
  execOperations: ExecOperations,
  parameters: GitValueSourceParameters,
  vararg args: String,
): String =
  ByteArrayOutputStream().use { baos ->
    execOperations.exec { spec ->
      spec.commandLine("git", *args)
      spec.standardOutput = baos
      spec.workingDir = parameters.workingDir.get().asFile
    }
    baos.toString().trim()
  }

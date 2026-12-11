package aktual.gradle

import java.io.File
import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.IgnoreEmptyDirectories
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.language.base.plugins.LifecycleBasePlugin.BUILD_TASK_NAME

/**
 * Generates one `<Dir>Responses` object per directory under [apiDir] holding fixture files, with
 * each file's contents as a string constant. Done in a task rather than the build script so that
 * changing a fixture doesn't invalidate the configuration cache.
 */
@CacheableTask
abstract class GenerateApiResponsesTask : DefaultTask() {
  init {
    group = BUILD_TASK_NAME
    description = "Generates Kotlin constants from the API response fixtures"
  }

  @get:InputDirectory
  @get:IgnoreEmptyDirectories
  @get:PathSensitive(PathSensitivity.RELATIVE)
  abstract val apiDir: DirectoryProperty

  @get:Input abstract val packageName: Property<String>

  @get:OutputDirectory abstract val outputDir: DirectoryProperty

  @TaskAction
  fun run() {
    val packageName = packageName.get()
    val outputDir = outputDir.get().asFile
    outputDir.deleteRecursively()
    val packageDir = outputDir.resolve(packageName.replace('.', '/'))
    packageDir.mkdirs()

    apiDir
      .get()
      .asFile
      .walkTopDown()
      .filter { it.isDirectory }
      .drop(1)
      .forEach { dir ->
        val files = dir.listFiles().orEmpty().filter(::shouldInclude).sortedBy { it.name }
        if (files.isEmpty()) return@forEach
        val className = dir.name.split("-").joinToString("") { it.capitalize() } + "Responses"
        packageDir.resolve("$className.kt").writeText(responsesClass(packageName, className, files))
      }
  }

  private fun responsesClass(packageName: String, className: String, files: List<File>): String =
    buildString {
      appendLine("package $packageName")
      appendLine()
      appendLine("public object $className {")
      val quotes = "\"".repeat(3)
      files.forEach { file ->
        val name = file.nameWithoutExtension.replace("-", "_").replace(".", "_").uppercase()
        val identifier = if (name.first().isDigit()) "`$name`" else name
        val content = file.readText().replace("$", $$"${'$'}")
        appendLine("  public const val $identifier: String = $quotes$content$quotes")
      }
      appendLine("}")
    }

  private fun String.capitalize() = replaceFirstChar { it.uppercaseChar() }

  // Avoids "error: string too large to encode using UTF-8 written instead as 'STRING_TOO_LARGE'."
  private fun shouldInclude(f: File): Boolean =
    f.isFile && f.extension.lowercase() != "rest" && f.length() < MAX_FILE_SIZE

  private companion object {
    const val MAX_FILE_SIZE = 100_000L
  }
}

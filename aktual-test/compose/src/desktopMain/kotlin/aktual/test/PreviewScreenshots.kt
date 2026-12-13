package aktual.test

import aktual.core.ui.MY_PHONE_HEIGHT_DP
import aktual.core.ui.MY_PHONE_WIDTH_DP
import aktual.core.ui.NoScreenshot
import java.io.File
import sergio.sastre.composable.preview.scanner.android.AndroidComposablePreviewScanner

/**
 * Renders the `@Preview` functions under the caller's package as PNGs, one per preview annotation
 * and `@PreviewParameter` value. Only runs through the `previewScreenshots` task, which passes the
 * output dir. CI compares them against main's. Skips previews marked [NoScreenshot].
 */
inline fun <reified T : Any> T.previewScreenshots() {
  val dir = System.getProperty("aktual.previews.dir")
  requireNotNull(dir) { "Run preview screenshots with the previewScreenshots task" }

  val previews =
    AndroidComposablePreviewScanner()
      .scanPackageTrees(javaClass.packageName)
      .excludeIfAnnotatedWithAnyOf(NoScreenshot::class.java)
      .includePrivatePreviews()
      .getPreviews()

  val generatedFiles = mutableSetOf<File>()
  val failures = mutableListOf<Pair<String, Throwable>>()

  previews.forEach { preview ->
    val info = preview.previewInfo
    // Previews without a fixed height get cropped to their content
    val hasSize = info.heightDp > 0

    val fileContainingPreview = preview.declaringClass.substringAfterLast('.').removeSuffix("Kt")
    val parts =
      listOfNotNull(
        "$fileContainingPreview.${preview.methodName}",
        preview.previewInfo.name.ifBlank { null },
        preview.previewIndexDisplayName?.takeIf(::isStableName) ?: preview.previewIndex?.toString(),
      )
    val screenshotFilename =
      parts.joinToString("_").replace(Regex("[^A-Za-z0-9._-]+"), "-").take(250)
    val screenshotFile = File(dir, screenshotFilename)
    val added = generatedFiles.add(screenshotFile)
    if (!added) {
      error("Couldn't generate '$screenshotFile', probably a duplicate? Try renaming one of them.")
    }

    // Keep going, so one broken preview doesn't hide the rest
    runCatching {
      screenshot(
        name = screenshotFilename,
        widthDp = info.widthDp.takeIf { it > 0 } ?: MY_PHONE_WIDTH_DP,
        heightDp = if (hasSize) info.heightDp else MY_PHONE_HEIGHT_DP,
        density = 1f,
        fitContent = !hasSize,
        outputDir = File(dir),
        tolerance = 8,
        content = preview::invoke,
      )
    }
      .onFailure { failures += screenshotFilename to it }
  }

  // Drop images of previews that were renamed or removed
  val expected = generatedFiles.map { "${it.name}.png" }.toSet()
  File(dir).listFiles { f -> f.extension == "png" && f.name !in expected }?.forEach { it.delete() }

  if (failures.isNotEmpty()) {
    val names = failures.joinToString("\n") { (name, e) -> "  $name: $e" }
    throw AssertionError("${failures.size} previews failed to render:\n$names", failures[0].second)
  }
}

// Lambdas and classes without their own toString print hashes that change on every run
@PublishedApi
internal fun isStableName(name: String): Boolean =
  name.length <= MAX_NAME_LENGTH && UNSTABLE_NAME.find(name) == null

private const val MAX_NAME_LENGTH = 40
private val UNSTABLE_NAME = Regex("@|0x|Lambda")

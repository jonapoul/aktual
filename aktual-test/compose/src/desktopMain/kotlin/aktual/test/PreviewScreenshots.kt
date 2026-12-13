package aktual.test

import aktual.core.ui.MY_PHONE_HEIGHT_DP
import aktual.core.ui.MY_PHONE_WIDTH_DP
import java.io.File
import sergio.sastre.composable.preview.scanner.android.AndroidComposablePreviewScanner

/**
 * Renders the `@Preview` functions under the caller's package as PNGs, one per preview annotation
 * and `@PreviewParameter` value. Only runs through the `previewScreenshots` task, which passes the
 * output dir. CI reruns it and fails if any image changed.
 */
inline fun <reified T : Any> T.previewScreenshots() {
  val dir = System.getProperty("aktual.previews.dir")
  requireNotNull(dir) { "Run preview screenshots with the previewScreenshots task" }

  val previews =
    AndroidComposablePreviewScanner()
      .scanPackageTrees(javaClass.packageName)
      .includePrivatePreviews()
      .getPreviews()

  val generatedFiles = mutableSetOf<File>()

  previews.forEach { preview ->
    val info = preview.previewInfo
    // Previews without a fixed size get cropped to their content
    val hasSize = info.widthDp > 0 && info.heightDp > 0

    val fileContainingPreview = preview.declaringClass.substringAfterLast('.').removeSuffix("Kt")
    val parts =
      listOfNotNull(
        "$fileContainingPreview.${preview.methodName}",
        preview.previewInfo.name.ifBlank { null },
        preview.previewIndexDisplayName ?: preview.previewIndex?.toString(),
      )
    val screenshotFilename =
      parts.joinToString("_").replace(Regex("[^A-Za-z0-9._-]+"), "-").take(250)
    val screenshotFile = File(dir, screenshotFilename)
    val added = generatedFiles.add(screenshotFile)
    if (!added) {
      error("Couldn't generate '$screenshotFile', probably a duplicate? Try renaming one of them.")
    }

    screenshot(
      name = screenshotFilename,
      widthDp = if (hasSize) info.widthDp else MY_PHONE_WIDTH_DP,
      heightDp = if (hasSize) info.heightDp else MY_PHONE_HEIGHT_DP,
      density = 1f,
      fitContent = !hasSize,
      outputDir = File(dir),
      tolerance = 8,
      content = preview::invoke,
    )
  }
}

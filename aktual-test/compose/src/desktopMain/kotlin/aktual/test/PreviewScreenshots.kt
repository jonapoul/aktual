package aktual.test

import aktual.core.ui.MY_PHONE_HEIGHT_DP
import aktual.core.ui.MY_PHONE_WIDTH_DP
import java.io.File
import sergio.sastre.composable.preview.scanner.android.AndroidComposablePreviewScanner
import sergio.sastre.composable.preview.scanner.android.AndroidPreviewInfo
import sergio.sastre.composable.preview.scanner.core.preview.ComposablePreview

/**
 * Renders the `@Preview` functions named in [include] from under [packageName] as PNGs, one per
 * preview annotation and `@PreviewParameter` value. Only runs through the `previewScreenshots`
 * task, which passes the output dir. CI reruns it and fails if any image changed.
 */
fun previewScreenshots(packageName: String, include: Set<String>) {
  val dir = System.getProperty(OUTPUT_DIR_PROPERTY)
  requireNotNull(dir) { "Run preview screenshots with the previewScreenshots task" }

  val previews =
    AndroidComposablePreviewScanner()
      .scanPackageTrees(packageName)
      .includePrivatePreviews()
      .getPreviews()
      .filter { it.methodName in include }

  val missing = include - previews.map { it.methodName }.toSet()
  require(missing.isEmpty()) { "No previews found under $packageName named $missing" }

  previews.forEach { preview -> render(preview, File(dir)) }
}

private fun render(preview: ComposablePreview<AndroidPreviewInfo>, dir: File) {
  val info = preview.previewInfo
  // Previews without a fixed size get cropped to their content
  val hasSize = info.widthDp > 0 && info.heightDp > 0
  screenshot(
    name = preview.fileName(),
    widthDp = if (hasSize) info.widthDp else MY_PHONE_WIDTH_DP,
    heightDp = if (hasSize) info.heightDp else MY_PHONE_HEIGHT_DP,
    density = DENSITY,
    fitContent = !hasSize,
    outputDir = dir,
    tolerance = TOLERANCE,
    content = { preview() },
  )
}

private fun ComposablePreview<AndroidPreviewInfo>.fileName(): String {
  val file = declaringClass.substringAfterLast('.').removeSuffix("Kt")
  val parts =
    listOfNotNull(
      "$file.$methodName",
      previewInfo.name.ifBlank { null },
      previewIndexDisplayName ?: previewIndex?.toString(),
    )
  return parts.joinToString("_").replace(UNSAFE_CHARS, "-")
}

private const val OUTPUT_DIR_PROPERTY = "aktual.previews.dir"
private const val DENSITY = 1f
private const val TOLERANCE = 8
private val UNSAFE_CHARS = Regex("[^A-Za-z0-9._-]+")

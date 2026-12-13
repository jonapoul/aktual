package aktual.core.ui

import aktual.test.previewScreenshots
import kotlin.test.Test

class PreviewScreenshots {
  @Test
  fun previews() =
    previewScreenshots(
      packageName = "aktual.core.ui",
      include = setOf("PreviewBanners", "PreviewCard"),
    )
}

package aktual.budget.model

// Stored by ordinal, so only ever append new entries
enum class BarEffect {
  None,
  Blur,
  Glass,

  // Blur that's strongest at each bar's screen edge, fading to nothing at the edge facing the
  // content
  ProgressiveBlur;

  companion object {
    val Default = Blur
  }
}

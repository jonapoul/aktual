package aktual.budget.model

// Stored by ordinal, so only ever append new entries
enum class BarEffect {
  None,
  Blur,
  ProgressiveBlur,
  Glass;

  companion object {
    val Default = Blur
  }
}

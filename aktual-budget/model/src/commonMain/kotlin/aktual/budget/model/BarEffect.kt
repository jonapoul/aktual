package aktual.budget.model

enum class BarEffect {
  None,
  Blur,
  Glass;

  companion {
    val Default = Blur
  }
}

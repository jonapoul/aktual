package aktual.core.model

enum class DistanceUnit {
  Metric,
  Imperial;

  companion {
    val Default = Imperial
  }
}

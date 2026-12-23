package aktual.logging

/** Ordered by severity, so entries can be compared. */
enum class LogPriority {
  VERBOSE,
  DEBUG,
  INFO,
  WARN,
  ERROR,
  ASSERT,
}

package aktual.budget.sync.vm

enum class SyncOverallState {
  NotStarted,
  InProgress,
  NeedsPassword,
  Failed,
  Succeeded,
}

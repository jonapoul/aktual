package aktual.budget.tags.vm.edit

sealed interface EditTagEvent {
  value object FinishedSaving : EditTagEvent
}

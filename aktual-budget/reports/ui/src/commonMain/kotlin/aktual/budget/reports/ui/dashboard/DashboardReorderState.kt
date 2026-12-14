package aktual.budget.reports.ui.dashboard

import aktual.budget.model.WidgetId
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList

// Holds the order while editing, which is only written to the database once editing finishes. The
// list or grid showing the cards moves them around through its own [CardDrag]
@Stable
internal class DashboardReorderState {
  var isEditing by mutableStateOf(false)
    private set

  var order by mutableStateOf(persistentListOf<WidgetId>())
    private set

  private var saved by mutableStateOf(persistentListOf<WidgetId>())
  private var synced: List<WidgetId>? = null

  // Whatever is dragging cards now, to let go of a held card when the order is saved or reset
  var drag: CardDrag? = null

  val hasChanges: Boolean
    get() = order != saved

  // While editing, keeps the edited order but takes in any reports added or removed meanwhile
  fun sync(ids: List<WidgetId>) {
    if (ids == synced) return
    synced = ids
    saved = ids.toPersistentList()
    order =
      if (isEditing) {
        (order.filter { it in saved } + saved.filter { it !in order }).toPersistentList()
      } else {
        saved
      }
  }

  fun startEditing() {
    isEditing = true
  }

  // Returns the new order if it changed. It stays shown until the database catches up
  fun finishEditing(): ImmutableList<WidgetId>? {
    drag?.dropHeld()
    isEditing = false
    val changed = order.takeIf { hasChanges }
    saved = order
    return changed
  }

  // Puts back the saved order, staying in edit mode
  fun revert() {
    drag?.dropHeld()
    order = saved
  }

  fun discard() {
    drag?.dropHeld()
    isEditing = false
    order = saved
  }

  fun move(id: WidgetId, to: Int) {
    val from = order.indexOf(id)
    if (from < 0 || from == to) return
    order = order.removingAt(from).addingAt(to, id)
  }

  companion object {
    // Keeps editing and the unsaved order across config changes
    val Saver =
      listSaver<DashboardReorderState, String>(
        save = { state -> if (state.isEditing) state.order.map { it.value } else emptyList() },
        restore = { saved ->
          DashboardReorderState().apply {
            isEditing = saved.isNotEmpty()
            order = saved.map(::WidgetId).toPersistentList()
          }
        },
      )
  }
}

internal interface CardDrag {
  fun dropHeld()
}

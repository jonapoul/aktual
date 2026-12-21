package aktual.about.ui.storage

import aktual.about.vm.ManageStorageState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

@Immutable
internal data class StorageColors(
  val budgets: ImmutableList<Color>,
  val logs: Color,
  val apiLog: Color,
  val cache: Color,
  val preferences: Color,
  val other: Color,
)

@Composable
internal fun rememberStorageColors(budgetCount: Int): StorageColors {
  val budgets = rememberDistinctColors(count = budgetCount.coerceAtLeast(1))
  // Muted, so app data reads as secondary to budgets in the donut
  val appData = rememberDistinctColors(count = 5, saturation = 0.25f)
  return remember(budgets, appData) {
    StorageColors(
      budgets = budgets,
      logs = appData[0],
      apiLog = appData[1],
      cache = appData[2],
      preferences = appData[3],
      other = appData[4],
    )
  }
}

@Composable
internal fun rememberSlices(
  state: ManageStorageState.Loaded,
  storageColors: StorageColors,
): ImmutableList<PieSlice> =
  remember(state, storageColors) {
    buildList {
      state.budgets.forEachIndexed { index, budget ->
        add(PieSlice(budget.id, budget.size.numBytes.toFloat(), storageColors.budgets[index]))
      }
      add(PieSlice("logs", state.logsSize.numBytes.toFloat(), storageColors.logs))
      add(PieSlice("apiLog", state.apiLogSize.numBytes.toFloat(), storageColors.apiLog))
      add(PieSlice("cache", state.cacheSize.numBytes.toFloat(), storageColors.cache))
      add(
        PieSlice(
          "preferences",
          state.preferencesSize.numBytes.toFloat(),
          storageColors.preferences,
        ),
      )
      add(PieSlice("other", state.otherSize.numBytes.toFloat(), storageColors.other))
    }
      .toImmutableList()
  }

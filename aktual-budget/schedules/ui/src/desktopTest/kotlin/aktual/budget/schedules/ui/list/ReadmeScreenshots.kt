package aktual.budget.schedules.ui.list

import aktual.budget.schedules.ui.list.ListSchedulesPreview.scheduleA
import aktual.budget.schedules.ui.list.ListSchedulesPreview.scheduleB
import aktual.budget.schedules.vm.list.Success
import aktual.test.readme.readmeScreenshot
import aktual.theme.MidnightColors
import kotlin.test.Test
import kotlinx.collections.immutable.persistentListOf

class ReadmeScreenshots {
  @Test
  fun schedules() =
    readmeScreenshot("feature_schedules", budgetName = "Demo Budget", colors = MidnightColors) {
      ListSchedulesScaffold(
        state = Success(schedules = persistentListOf(scheduleA, scheduleB), sort = Default),
        showCompleted = false,
        onAction = {},
      )
    }
}

package aktual.prefs

import aktual.test.assertThatNextEmissionIsEqualTo
import aktual.test.buildPreferences
import aktual.test.unconfinedDispatcher
import app.cash.turbine.test
import kotlin.test.Test
import kotlinx.coroutines.test.runTest

class ReportPreferencesTest {
  @Test
  fun `Dashboard view`() = runTest {
    val preferences = ReportPreferencesImpl(buildPreferences(unconfinedDispatcher))
    with(preferences.dashboardView) {
      asFlow().test {
        // Given nothing has been stored yet
        assertThatNextEmissionIsEqualTo(Grid)

        // When rows are stored
        set(Rows)

        // Then it round-trips
        assertThatNextEmissionIsEqualTo(Rows)
        cancelAndIgnoreRemainingEvents()
      }
    }
  }
}

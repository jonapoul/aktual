package aktual.budget.reports.components

import aktual.budget.model.WidgetId
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.unit.sp
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import kotlin.test.Test
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

class MatchedNumberSizesTest {
  private val sizes = MatchedNumberSizes()

  @Test
  fun `Waits for every card before sharing the smallest size`() = runTest {
    sizes.updateMembers(persistentSetOf(A, B))
    launch { sizes.settle() }
    runCurrent()

    sizes.report(A, 90.sp)
    Snapshot.sendApplyNotifications()
    runCurrent()
    assertThat(sizes.size).isNull()

    sizes.report(B, 48.sp)
    Snapshot.sendApplyNotifications()
    runCurrent()
    assertThat(sizes.size).isEqualTo(48.sp)
  }

  @Test
  fun `Stops waiting for a card that never reports`() = runTest {
    sizes.updateMembers(persistentSetOf(A, B))
    sizes.report(A, 90.sp)
    launch { sizes.settle() }

    advanceTimeBy(delayTimeMillis = 999)
    assertThat(sizes.size).isNull()

    advanceTimeBy(delayTimeMillis = 2)
    assertThat(sizes.size).isEqualTo(90.sp)
  }

  @Test
  fun `Keeps showing while a new card loads, and grows when one leaves`() = runTest {
    sizes.updateMembers(persistentSetOf(A))
    sizes.report(A, 90.sp)
    sizes.settle()

    sizes.updateMembers(persistentSetOf(A, B))
    assertThat(sizes.size).isEqualTo(90.sp)

    sizes.report(B, 48.sp)
    assertThat(sizes.size).isEqualTo(48.sp)

    sizes.updateMembers(persistentSetOf(A))
    assertThat(sizes.size).isEqualTo(90.sp)
  }

  private companion object {
    val A = WidgetId("a")
    val B = WidgetId("b")
  }
}

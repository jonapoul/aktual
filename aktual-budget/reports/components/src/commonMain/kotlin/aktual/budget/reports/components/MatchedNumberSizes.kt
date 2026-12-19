package aktual.budget.reports.components

import aktual.budget.model.WidgetId
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.TextUnit
import kotlin.time.Duration.Companion.seconds
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

// packages/desktop-client/src/components/reports/MatchedFontSize.tsx

/**
 * Shares one number size between a dashboard's matched summary cards, the largest that fits them
 * all. Each card reports the largest size that fits its own number.
 */
@Stable
class MatchedNumberSizes {
  private val fits = mutableStateMapOf<WidgetId, TextUnit>()
  private var members by mutableStateOf<ImmutableSet<WidgetId>>(persistentSetOf())
  private var isSettled by mutableStateOf(false)

  // Null until settled
  val size: TextUnit? by derivedStateOf {
    if (isSettled) members.mapNotNull { fits[it] }.minByOrNull { it.value } else null
  }

  fun updateMembers(ids: ImmutableSet<WidgetId>) {
    members = ids
    fits.keys.retainAll(ids)
  }

  fun report(id: WidgetId, fit: TextUnit) {
    fits[id] = fit
  }

  // Waits for every card, so they show together instead of shrinking as each one loads. Gives up
  // after a while, since a card that fails to load never reports a size
  suspend fun settle() {
    withTimeoutOrNull(MAX_WAIT) {
      snapshotFlow { members.isNotEmpty() && members.all { it in fits } }.first { it }
    }
    isSettled = true
  }

  private companion object {
    val MAX_WAIT = 1.seconds
  }
}

@Immutable internal value class MatchedNumber(val id: WidgetId, val sizes: MatchedNumberSizes)

// Null outside a dashboard, where matched numbers fit their own card
internal val LocalMatchedNumber = staticCompositionLocalOf<MatchedNumber?> { null }

@Composable
fun ProvideMatchedNumber(
  id: WidgetId,
  sizes: MatchedNumberSizes?,
  content: @Composable () -> Unit,
) {
  val number = remember(id, sizes) { sizes?.let { MatchedNumber(id, it) } }
  CompositionLocalProvider(LocalMatchedNumber provides number, content = content)
}

@Composable
internal fun MatchedNumber.share(fit: TextUnit): TextUnit? {
  SideEffect(this, fit) { sizes.report(id, fit) }
  return sizes.size
}

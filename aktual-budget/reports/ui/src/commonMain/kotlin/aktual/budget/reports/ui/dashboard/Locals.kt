package aktual.budget.reports.ui.dashboard

import aktual.budget.model.CustomReportId
import aktual.budget.reports.components.MatchedNumberSizes
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentMapOf

// False once the home page has no room for another pinned report
internal val LocalCanPinReports = compositionLocalOf { false }

// The size shared by the page's matched summary cards
internal val LocalMatchedNumberSizes = staticCompositionLocalOf<MatchedNumberSizes?> { null }

// Names already taken by custom reports, to reject duplicates when renaming one
internal val LocalCustomReportNames =
  compositionLocalOf<ImmutableMap<CustomReportId, String>> { persistentMapOf() }

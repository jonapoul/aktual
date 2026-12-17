package aktual.budget.reports.ui

import aktual.budget.reports.vm.SummaryFontSizeMode
import kotlinx.collections.immutable.persistentListOf

// In upstream's order, see packages/desktop-client/src/components/reports/summaryFontSizeModes.ts
internal val NUMBER_SIZE_MODES = persistentListOf<SummaryFontSizeMode>(Matched, Dynamic, Static)

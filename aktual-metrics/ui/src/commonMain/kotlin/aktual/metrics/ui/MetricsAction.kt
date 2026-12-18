package aktual.metrics.ui

import androidx.compose.runtime.Immutable

@Immutable internal sealed interface MetricsAction

internal value object NavBack : MetricsAction

internal value object Refresh : MetricsAction

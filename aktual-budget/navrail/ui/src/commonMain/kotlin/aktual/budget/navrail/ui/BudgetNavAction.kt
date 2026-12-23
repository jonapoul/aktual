package aktual.budget.navrail.ui

import aktual.core.nav.SettingsHighlight
import androidx.compose.runtime.Immutable
import kotlin.jvm.JvmInline

// Everything the budget menus can do. BudgetNavAction is the part handled outside the budget
@Immutable internal sealed interface BudgetMenuAction

internal data object RenameBudget : BudgetMenuAction

internal data object ExportBudget : BudgetMenuAction

internal data object UploadBudget : BudgetMenuAction

internal data object OpenApiKeys : BudgetMenuAction

internal data object OpenUserAccess : BudgetMenuAction

internal data object OpenNightlyUpdate : BudgetMenuAction

internal data object OpenPasswordWarning : BudgetMenuAction

internal data object OpenSyncHistoryWarning : BudgetMenuAction

@JvmInline internal value class SetSidebarPinned(val isPinned: Boolean) : BudgetMenuAction

@Immutable internal sealed interface BudgetNavAction : BudgetMenuAction

internal data object SwitchFile : BudgetNavAction

internal data object LogOut : BudgetNavAction

internal data object SignOut : BudgetNavAction

internal data object ExitDemo : BudgetNavAction

internal data object Settings : BudgetNavAction

internal data object OpenUsers : BudgetNavAction

internal data object ChangePassword : BudgetNavAction

internal data object About : BudgetNavAction

@JvmInline internal value class ResetSync(val highlight: SettingsHighlight) : BudgetNavAction

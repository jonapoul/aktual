package aktual.budget.navrail.ui

import aktual.core.nav.SettingsHighlight
import androidx.compose.runtime.Immutable

// Everything the budget menus can do. BudgetNavAction is the part handled outside the budget
@Immutable internal sealed interface BudgetMenuAction

internal value object RenameBudget : BudgetMenuAction

internal value object ExportBudget : BudgetMenuAction

internal value object UploadBudget : BudgetMenuAction

internal value object OpenApiKeys : BudgetMenuAction

internal value object OpenUserAccess : BudgetMenuAction

internal value object OpenNightlyUpdate : BudgetMenuAction

internal value object OpenPasswordWarning : BudgetMenuAction

internal value object OpenSyncHistoryWarning : BudgetMenuAction

@JvmInline internal value class SetSidebarPinned(val isPinned: Boolean) : BudgetMenuAction

@Immutable internal sealed interface BudgetNavAction : BudgetMenuAction

internal value object SwitchFile : BudgetNavAction

internal value object LogOut : BudgetNavAction

internal value object SignOut : BudgetNavAction

internal value object ExitDemo : BudgetNavAction

internal value object Settings : BudgetNavAction

internal value object OpenUsers : BudgetNavAction

internal value object ChangePassword : BudgetNavAction

internal value object About : BudgetNavAction

@JvmInline internal value class ResetSync(val highlight: SettingsHighlight) : BudgetNavAction

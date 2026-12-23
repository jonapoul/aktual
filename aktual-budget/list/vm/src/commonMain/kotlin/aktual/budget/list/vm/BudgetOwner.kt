package aktual.budget.list.vm

import aktual.budget.model.Budget
import aktual.budget.model.BudgetUserWithAccess
import aktual.core.model.UserId
import androidx.compose.runtime.Immutable
import kotlin.jvm.JvmInline

@Immutable
sealed interface BudgetOwner {
  @JvmInline value class Named(val name: String) : BudgetOwner

  // The anonymous user that owns budgets made before the server had multiple users
  data object Server : BudgetOwner

  data object Unassigned : BudgetOwner
}

/**
 * Who owns the budget, or null if it's the current user or the server doesn't have multiple users.
 *
 * See packages/desktop-client/src/components/manager/BudgetFileSelection.tsx
 */
fun Budget.otherOwner(currentUserId: UserId?): BudgetOwner? {
  if (currentUserId == null) return null
  val [owner, users] =
    when (this) {
      is Remote -> owner to usersWithAccess
      is Synced -> owner to usersWithAccess
      is Detached -> owner to usersWithAccess
      is Local,
      is Broken,
      is Unknown -> return null
    }
  if (owner == currentUserId.value) return null
  return users.firstOrNull { it.isOwner }.toOwner()
}

private fun BudgetUserWithAccess?.toOwner(): BudgetOwner =
  when {
    this == null -> Unassigned
    userName.isEmpty() -> Server
    else -> BudgetOwner.Named(displayName?.takeIf { it.isNotBlank() } ?: userName)
  }

@file:Suppress("StringLiteralDuplication")

package aktual.budget.list.ui

import aktual.budget.model.Budget
import aktual.budget.model.BudgetId

internal val PreviewBudgetSynced =
  Budget.Synced(
    name = "Main Budget",
    hasKey = true,
    encryptKeyId = "abc123",
    cloudFileId = BudgetId("abc123"),
    groupId = "abc123",
    owner = null,
    localId = BudgetId("abc123"),
  )

internal val PreviewBudgetRemote =
  Budget.Remote(
    name = "Remote Budget",
    hasKey = false,
    encryptKeyId = null,
    cloudFileId = BudgetId("def456"),
    groupId = "def456",
    owner = null,
  )

internal val PreviewBudgetBroken =
  Budget.Broken(
    name = "Broken Budget",
    hasKey = false,
    encryptKeyId = null,
    cloudFileId = BudgetId("ghi789"),
    groupId = "ghi789",
    localId = BudgetId("ghi789"),
  )

internal val PreviewBudgetLocal =
  Budget.Local(
    id = BudgetId("local123"),
    name = "Sole trader 2026",
    hasKey = false,
    encryptKeyId = null,
  )

internal val PreviewBudgetDetached =
  Budget.Detached(
    name = "Shared expenses",
    hasKey = false,
    encryptKeyId = null,
    cloudFileId = BudgetId("jkl012"),
    groupId = "jkl012",
    owner = null,
    localId = BudgetId("jkl012"),
  )

internal val PreviewBudgetNeedsKey =
  Budget.Remote(
    name = "Parents",
    hasKey = false,
    encryptKeyId = "key",
    cloudFileId = BudgetId("mno345"),
    groupId = "mno345",
    owner = null,
  )

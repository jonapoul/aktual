package aktual.budget.list.vm

import aktual.budget.model.Budget

/** Encrypted, but the key isn't saved. Local-only budgets are already decrypted on disk. */
val Budget.needsKey: Boolean
  get() = encryptKeyId != null && !hasKey && this !is Local

val Budget.isOnDevice: Boolean
  get() = this !is Remote

// Broken ones are gone from the server, and offline ones can't reach it
val Budget.isDeletableFromServer: Boolean
  get() = this is Cloud && this !is Broken && this !is Unknown

internal fun Budget.matches(query: String): Boolean =
  query.isEmpty() || name.contains(query, ignoreCase = true)

// Broken ones can't open, and remote ones need downloading first
internal val Budget.canBeLastOpened: Boolean
  get() = this !is Broken && this !is Remote

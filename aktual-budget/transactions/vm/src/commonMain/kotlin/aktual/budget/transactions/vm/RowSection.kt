package aktual.budget.transactions.vm

import aktual.budget.model.Amount
import aktual.budget.transactions.domain.TransactionSection
import androidx.compose.runtime.Immutable

// The part of a sorted list a row is in, with how many rows it has and their total
@Immutable data class RowSection(val section: TransactionSection, val count: Int, val total: Amount)

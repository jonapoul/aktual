package aktual.prefs.vm.transactions

import aktual.prefs.vm.BooleanPreference
import androidx.compose.runtime.Immutable

@Immutable
value class TransactionSettingsState(
  val alternateRowColours: BooleanPreference,
  val expandSplits: BooleanPreference,
)

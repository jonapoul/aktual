package aktual.budget.banksync.domain

import androidx.compose.runtime.Immutable
import kotlin.jvm.JvmInline
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

@Immutable
sealed interface LastBankSync {
  data object Never : LastBankSync

  data object JustNow : LastBankSync

  @JvmInline value class MinutesAgo(val minutes: Int) : LastBankSync

  @JvmInline value class HoursAgo(val hours: Int) : LastBankSync

  @JvmInline value class DaysAgo(val days: Int) : LastBankSync
}

fun lastBankSync(lastSync: Instant?, now: Instant): LastBankSync {
  if (lastSync == null) return Never
  val elapsed = now - lastSync
  return when {
    elapsed < 1.minutes -> JustNow
    elapsed < 1.hours -> LastBankSync.MinutesAgo(elapsed.inWholeMinutes.toInt())
    elapsed < 1.days -> LastBankSync.HoursAgo(elapsed.inWholeHours.toInt())
    else -> LastBankSync.DaysAgo(elapsed.inWholeDays.toInt())
  }
}

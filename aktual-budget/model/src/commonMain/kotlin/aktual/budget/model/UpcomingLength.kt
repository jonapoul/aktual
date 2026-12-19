package aktual.budget.model

import androidx.compose.runtime.Immutable
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.until
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

// packages/loot-core/src/shared/schedules.ts
@Immutable
@Serializable(UpcomingLengthSerializer::class)
sealed interface UpcomingLength {
  value object OneMonth : UpcomingLength

  value object CurrentMonth : UpcomingLength

  value class Days(val count: Int) : UpcomingLength

  value class Weeks(val count: Int) : UpcomingLength

  value class Months(val count: Int) : UpcomingLength

  value class Years(val count: Int) : UpcomingLength

  fun encode(): String =
    when (this) {
      OneMonth -> "oneMonth"
      CurrentMonth -> "currentMonth"
      is Days -> "$count-day"
      is Months -> "$count-month"
      is Weeks -> "$count-week"
      is Years -> "$count-year"
    }

  companion object {
    fun decode(string: String): UpcomingLength =
      when {
        string == "oneMonth" -> OneMonth
        string == "currentMonth" -> CurrentMonth
        "-" in string -> parseCounted(string)
        else -> Days(count = string.toInt())
      }

    private fun parseCounted(string: String): UpcomingLength {
      val [num, unit] = string.split("-")
      val count = num.toInt()
      return when (unit) {
        "day" -> Days(count)
        "week" -> Weeks(count)
        "month" -> Months(count)
        "year" -> Years(count)
        else -> Days(count = 7)
      }
    }
  }
}

// packages/loot-core/src/shared/schedules.ts getUpcomingDays
@Suppress("MagicNumber")
fun UpcomingLength.upcomingDays(today: LocalDate): Int {
  val startOfMonth = LocalDate(today.year, today.month, 1)
  val startOfNextMonth = startOfMonth.plus(1, MONTH)
  return when (this) {
    CurrentMonth -> startOfNextMonth.minus(1, DAY).day - today.day
    OneMonth -> startOfMonth.until(startOfNextMonth, DAY).toInt()
    is Days -> count
    is Weeks -> count * 7
    is Months -> startOfMonth.until(startOfMonth.plus(count, MONTH), DAY).toInt() + 1
    is Years -> startOfMonth.until(startOfMonth.plus(count * 12, MONTH), DAY).toInt() + 1
  }
}

internal object UpcomingLengthSerializer : KSerializer<UpcomingLength> {
  override val descriptor = PrimitiveSerialDescriptor("UpcomingLength", STRING)

  override fun deserialize(decoder: Decoder): UpcomingLength =
    UpcomingLength.decode(decoder.decodeString())

  override fun serialize(encoder: Encoder, value: UpcomingLength) =
    encoder.encodeString(value.encode())
}

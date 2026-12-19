package aktual.budget.model

import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonElement

/**
 * One line of a category's goal definition. From packages/loot-core/src/types/models/templates.ts.
 * Amounts are in whole currency units, not cents. Read and write these with [TemplateJson].
 */
@Serializable
sealed interface Template {
  // Lower priorities are budgeted first
  sealed interface Prioritised : Template {
    val priority: Int
  }

  // Positive adjustments increase the amount, negative ones decrease it
  sealed interface Adjustable : Prioritised {
    val adjustment: Double?
    val adjustmentType: AdjustmentType?
  }

  // The category is an income category's name or ID, "all income" or "available funds"
  @Serializable
  @SerialName("percentage")
  value class Percentage(
    @SerialName("percent") val percent: JsNumber,
    @SerialName("previous") val previous: Boolean,
    @SerialName("category") val category: String,
    @SerialName("priority") override val priority: Int,
    @SerialName("description") val description: String? = null,
  ) : Prioritised

  @Serializable
  @SerialName("periodic")
  value class Periodic(
    @SerialName("amount") val amount: JsNumber,
    @SerialName("period") val period: Period,
    // Null starts from the month being budgeted
    @SerialName("starting") val starting: LocalDate? = null,
    @SerialName("limit") val limit: Limit? = null,
    @SerialName("priority") override val priority: Int,
    @SerialName("description") val description: String? = null,
  ) : Prioritised

  // Repeats every [repeat] months, or years if [annual]. Only happens once if neither is set
  @Serializable
  @SerialName("by")
  data class By(
    @SerialName("amount") val amount: JsNumber,
    @SerialName("month") val month: YearMonth,
    @SerialName("annual") val annual: Boolean? = null,
    @SerialName("repeat") val repeat: Int? = null,
    @SerialName("priority") override val priority: Int,
    @SerialName("description") val description: String? = null,
  ) : Prioritised

  @Serializable
  @SerialName("spend")
  value class Spend(
    @SerialName("amount") val amount: JsNumber,
    @SerialName("month") val month: YearMonth,
    @SerialName("from") val from: YearMonth,
    @SerialName("annual") val annual: Boolean? = null,
    @SerialName("repeat") val repeat: Int? = null,
    @SerialName("priority") override val priority: Int,
    @SerialName("description") val description: String? = null,
  ) : Prioritised

  // Without a monthly amount, this fills the category up to its limit
  @Serializable
  @SerialName("simple")
  value class Simple(
    @SerialName("monthly") val monthly: JsNumber? = null,
    @SerialName("limit") val limit: Limit? = null,
    @SerialName("priority") override val priority: Int,
    @SerialName("description") val description: String? = null,
  ) : Prioritised

  // Notes only have the schedule's name
  @Serializable
  @SerialName("schedule")
  data class Schedule(
    @SerialName("name") val name: String? = null,
    @SerialName("scheduleId") val scheduleId: ScheduleId? = null,
    @SerialName("full") val full: Boolean = false,
    @SerialName("adjustment") override val adjustment: JsNumber? = null,
    @SerialName("adjustmentType") override val adjustmentType: AdjustmentType? = null,
    @SerialName("priority") override val priority: Int,
    @SerialName("description") val description: String? = null,
  ) : Adjustable

  @Serializable
  @SerialName("average")
  value class Average(
    @SerialName("numMonths") val numMonths: Int,
    @SerialName("adjustment") override val adjustment: JsNumber? = null,
    @SerialName("adjustmentType") override val adjustmentType: AdjustmentType? = null,
    @SerialName("priority") override val priority: Int,
    @SerialName("description") val description: String? = null,
  ) : Adjustable

  // The average of the weeks before the month, once for every [weekday] in the month
  @Serializable
  @SerialName("weeklyAverage")
  value class WeeklyAverage(
    @SerialName("numWeeks") val numWeeks: Int,
    @SerialName("weekday") @Serializable(WeekdaySerializer::class) val weekday: DayOfWeek,
    @SerialName("adjustment") override val adjustment: JsNumber? = null,
    @SerialName("adjustmentType") override val adjustmentType: AdjustmentType? = null,
    @SerialName("priority") override val priority: Int,
    @SerialName("description") val description: String? = null,
  ) : Adjustable

  @Serializable
  @SerialName("copy")
  value class Copy(
    @SerialName("lookBack") val lookBack: Int,
    // Notes can have one, but upstream doesn't apply it
    @SerialName("limit") val limit: Limit? = null,
    @SerialName("priority") override val priority: Int,
    @SerialName("description") val description: String? = null,
  ) : Prioritised

  // Shares out what's left after every priority, by weight
  @Serializable
  @SerialName("remainder")
  value class Remainder(
    @SerialName("weight") val weight: JsNumber,
    @SerialName("limit") val limit: Limit? = null,
    @SerialName("description") val description: String? = null,
  ) : Template

  // Fills the category up to its [Cap]
  @Serializable
  @SerialName("refill")
  value class Refill(
    @SerialName("priority") override val priority: Int,
    @SerialName("description") val description: String? = null,
  ) : Prioritised

  // A limit on the whole category
  @Serializable
  @SerialName("limit")
  value class Cap(
    @SerialName("amount") val amount: JsNumber,
    @SerialName("hold") val hold: Boolean = false,
    @SerialName("period") val period: LimitPeriod,
    @SerialName("start") val start: LocalDate? = null,
    @SerialName("description") val description: String? = null,
  ) : Template

  // A long-term goal for the balance, which doesn't budget anything itself
  @Serializable
  @SerialName("goal")
  value class LongTermGoal(
    @SerialName("amount") val amount: JsNumber,
    @SerialName("description") val description: String? = null,
  ) : Template

  // A template line in the notes that couldn't be read
  @Serializable
  @SerialName("error")
  value class Invalid(
    @SerialName("line") val line: String,
    @SerialName("error") val error: String,
    @SerialName("description") val description: String? = null,
  ) : Template

  // From a newer upstream version, kept as it was stored
  @Serializable
  @SerialName("unknown")
  value class Unknown(@SerialName("json") val json: JsonElement) : Template

  // Unless [hold] is set, anything already over the limit goes back to To Budget
  @Serializable
  value class Limit(
    @SerialName("amount") val amount: JsNumber,
    @SerialName("hold") val hold: Boolean = false,
    @SerialName("period") val period: LimitPeriod,
    // Weekly limits only
    @SerialName("start") val start: LocalDate? = null,
  )

  @Serializable
  value class Period(
    @SerialName("period") val unit: PeriodUnit,
    @SerialName("amount") val amount: Int,
  )

  @Serializable
  enum class PeriodUnit {
    @SerialName("day") Day,
    @SerialName("week") Week,
    @SerialName("month") Month,
    @SerialName("year") Year,
  }

  @Serializable
  enum class LimitPeriod {
    @SerialName("daily") Daily,
    @SerialName("weekly") Weekly,
    @SerialName("monthly") Monthly,
  }

  @Serializable
  enum class AdjustmentType {
    @SerialName("percent") Percent,
    @SerialName("fixed") Fixed,
  }
}

private typealias JsNumber = @Serializable(JsNumberSerializer::class) Double

// Writes whole numbers without a decimal point, as JavaScript does
private object JsNumberSerializer : KSerializer<Double> {
  override val descriptor = PrimitiveSerialDescriptor("aktual.JsNumber", DOUBLE)

  override fun deserialize(decoder: Decoder): Double = decoder.decodeDouble()

  override fun serialize(encoder: Encoder, value: Double) {
    val whole = value.toLong()
    if (whole.toDouble() == value) encoder.encodeLong(whole) else encoder.encodeDouble(value)
  }
}

private object WeekdaySerializer : KSerializer<DayOfWeek> {
  override val descriptor = PrimitiveSerialDescriptor("aktual.Weekday", STRING)

  override fun deserialize(decoder: Decoder): DayOfWeek =
    DayOfWeek.valueOf(decoder.decodeString().uppercase())

  override fun serialize(encoder: Encoder, value: DayOfWeek) =
    encoder.encodeString(value.name.lowercase())
}

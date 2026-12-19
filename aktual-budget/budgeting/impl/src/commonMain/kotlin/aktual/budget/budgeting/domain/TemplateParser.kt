package aktual.budget.budgeting.domain

import aktual.budget.model.Template
import aktual.budget.model.Template.AdjustmentType
import aktual.budget.model.Template.Limit
import aktual.budget.model.Template.LimitPeriod
import aktual.budget.model.Template.Period
import aktual.budget.model.Template.PeriodUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth

// Null if the line can't be read
internal fun parseTemplate(line: String, description: String? = null): Template? =
  TemplateParser(line, description).parse()

/**
 * packages/loot-core/src/server/budget/goal-template.pegjs, including its quirks: the first type
 * that matches the start of the line is used, even if the rest of the line then can't be read.
 * Unlike upstream, dates that don't exist are rejected.
 */
@Suppress("TooManyFunctions") // One per rule in the grammar
private class TemplateParser(line: String, private val description: String?) {
  private val scanner = LineScanner(line)

  fun parse(): Template? =
    scanner
      .optional {
        scanner.firstOf(
          ::percentage,
          ::periodic,
          ::byOrSpend,
          ::simple,
          ::schedule,
          ::remainder,
          ::weeklyAverage,
          ::average,
          ::copy,
          ::goal,
        )
      }
      ?.takeIf { scanner.isAtEnd }

  private fun percentage(): Template {
    val priority = template()
    scanner.spaces()
    val percent = scanner.decimal()
    scanner.word("%")
    scanner.word("of")
    val previous = optionalWord("previous")
    scanner.spaces()
    val category = scanner.textUntil(unreadable = "\r\n\t")
    return Template.Percentage(percent, previous, category, priority, description)
  }

  private fun periodic(): Template {
    val priority = template()
    val amount = amount()
    repeatEvery()
    val period = period()
    scanner.word("starting")
    val starting = date()
    val limit = scanner.optional(::limit)
    return Template.Periodic(amount, period, starting, limit, priority, description)
  }

  private fun byOrSpend(): Template {
    val priority = template()
    val amount = amount(canBeNegative = false)
    scanner.word("by")
    val month = month()
    val from = scanner.optional {
      scanner.word("spend")
      scanner.word("from")
      month()
    }
    val repeat = scanner.optional(::repeat)
    val annual = repeat?.annual
    val count = repeat?.count
    return if (from == null) {
      Template.By(amount, month, annual, count, priority, description)
    } else {
      Template.Spend(amount, month, from, annual, count, priority, description)
    }
  }

  private fun simple(): Template {
    val priority = template()
    val monthly = scanner.optional { amount() }
    val limit = if (monthly == null) limit() else scanner.optional(::limit)
    return Template.Simple(monthly, limit, priority, description)
  }

  private fun schedule(): Template {
    val priority = template()
    scanner.word("schedule")
    // Any name starting with "full" reads as this, with or without a space after it
    val full = optionalWord("full")
    scanner.spaces()
    if (scanner.optional(::adjustmentStart) != null) scanner.mismatch()
    val name = scanner.textUntil(unreadable = "\r\n", end = ::adjustmentStart).trim()
    val adjustment = scanner.optional(::adjustment)
    return Template.Schedule(
      name = name,
      full = full,
      adjustment = adjustment?.amount,
      adjustmentType = adjustment?.type,
      priority = priority,
      description = description,
    )
  }

  // Runs after every priority, so its own is ignored
  private fun remainder(): Template {
    template()
    scanner.word("remainder")
    val weight = scanner.optional {
      scanner.spaces()
      scanner.positiveInt()
    }
    val limit = scanner.optional(::limit)
    return Template.Remainder(weight = (weight ?: 1).toDouble(), limit, description)
  }

  private fun weeklyAverage(): Template {
    val priority = template()
    scanner.word("average")
    val weeks = count()
    scanner.word("week")
    scanner.optional { scanner.literal("s") }
    scanner.word("on")
    scanner.spaces()
    val weekday =
      DayOfWeek.entries.firstOrNull { day ->
        scanner.optional { scanner.literal(day.name) } != null
      } ?: scanner.mismatch()
    val adjustment = scanner.optional(::adjustment)
    return Template.WeeklyAverage(
      numWeeks = weeks,
      weekday = weekday,
      adjustment = adjustment?.amount,
      adjustmentType = adjustment?.type,
      priority = priority,
      description = description,
    )
  }

  private fun average(): Template {
    val priority = template()
    scanner.word("average")
    val months = count()
    optionalWord("months")
    val adjustment = scanner.optional(::adjustment)
    return Template.Average(
      numMonths = months,
      adjustment = adjustment?.amount,
      adjustmentType = adjustment?.type,
      priority = priority,
      description = description,
    )
  }

  private fun copy(): Template {
    val priority = template()
    scanner.word("copy from")
    val lookBack = count()
    scanner.word("months ago")
    val limit = scanner.optional(::limit)
    return Template.Copy(lookBack, limit, priority, description)
  }

  private fun goal(): Template {
    scanner.literal("#goal")
    return Template.LongTermGoal(amountWithoutSpaces(), description)
  }

  // Returns the priority, which is 0 when there isn't one
  private fun template(): Int {
    scanner.literal("#template", ignoreCase = false)
    return scanner.optional {
      scanner.literal("-")
      scanner.digits().toIntOrNull() ?: scanner.mismatch()
    } ?: 0
  }

  private fun amount(canBeNegative: Boolean = true): Double {
    scanner.spaces()
    return amountWithoutSpaces(canBeNegative)
  }

  // Only allows spaces after the currency symbol, so upstream can't read "#goal $10"
  private fun amountWithoutSpaces(canBeNegative: Boolean = true): Double {
    scanner.skipIf { it.category == CURRENCY_SYMBOL }
    scanner.spaces()
    val isNegative = canBeNegative && scanner.skipIf { it == '-' }
    val amount = scanner.decimal(maxDecimals = 2)
    return if (isNegative) 0 - amount else amount
  }

  private fun limit(): Limit {
    scanner.word("up")
    scanner.word("to")
    val amount = amount()
    val weeklyStart = scanner.optional {
      scanner.word("per week starting")
      date()
    }
    val period =
      when {
        weeklyStart != null -> LimitPeriod.Weekly
        optionalWord("per day") -> LimitPeriod.Daily
        else -> LimitPeriod.Monthly
      }
    return Limit(amount, hold = optionalWord("hold"), period, weeklyStart)
  }

  private fun period(): Period {
    val count = scanner.optional(::count)
    val unit =
      if (count == null) {
        firstWord("day" to PeriodUnit.Day, "week" to PeriodUnit.Week, "year" to PeriodUnit.Year)
      } else {
        firstWord(
          "days" to PeriodUnit.Day,
          "weeks" to PeriodUnit.Week,
          "months" to PeriodUnit.Month,
          "years" to PeriodUnit.Year,
        )
      }
    return Period(unit, amount = count ?: 1)
  }

  private fun repeat(): Repeat {
    repeatEvery()
    val count = scanner.optional(::count)
    val annual =
      if (count == null) {
        firstWord("month" to false, "year" to true)
      } else {
        firstWord("months" to false, "years" to true)
      }
    return Repeat(annual, count)
  }

  private fun repeatEvery() {
    scanner.word("repeat")
    scanner.word("every")
  }

  private fun adjustmentStart() {
    scanner.spaces()
    firstWord("[increase" to Unit, "[decrease" to Unit)
  }

  private fun adjustment(): Adjustment {
    scanner.word("[")
    val isIncrease = scanner.optional { scanner.literal("increase") } != null
    if (!isIncrease) scanner.literal("decrease")
    scanner.spaces()
    val amount = scanner.decimal()
    val type = if (optionalWord("%")) AdjustmentType.Percent else AdjustmentType.Fixed
    scanner.literal("]")
    return Adjustment(if (isIncrease) amount else 0 - amount, type)
  }

  private fun count(): Int {
    scanner.spaces()
    return scanner.positiveInt()
  }

  private fun month(): YearMonth {
    scanner.spaces()
    val year = scanner.digits(count = 4)
    scanner.literal("-")
    val month = scanner.digits(count = 2)
    return YearMonth.Formats.ISO.parseOrNull("$year-$month") ?: scanner.mismatch()
  }

  private fun date(): LocalDate {
    val month = month()
    scanner.literal("-")
    val day = scanner.digits(count = 2)
    return LocalDate.Formats.ISO.parseOrNull("$month-$day") ?: scanner.mismatch()
  }

  private fun optionalWord(word: String): Boolean = scanner.optional { scanner.word(word) } != null

  private fun <T : Any> firstWord(vararg words: Pair<String, T>): T =
    words.firstNotNullOfOrNull { [word, value] -> value.takeIf { optionalWord(word) } }
      ?: scanner.mismatch()

  private value class Repeat(val annual: Boolean, val count: Int?)

  private value class Adjustment(val amount: Double, val type: AdjustmentType)
}

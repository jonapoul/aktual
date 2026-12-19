package aktual.budget.formula

// Mirrors the cell values HyperFormula produces, so formulas evaluate the same as upstream
sealed interface FormulaValue

value class NumberValue(val value: Double) : FormulaValue

value class TextValue(val value: String) : FormulaValue

value class BooleanValue(val value: Boolean) : FormulaValue

value object EmptyValue : FormulaValue

value class ErrorValue(
  val type: FormulaErrorType,
  val reason: ErrorReason? = null,
  // What the reason refers to, e.g. the name of an unknown function
  val subject: String? = null,
) : FormulaValue

value class ArrayValue(val rows: List<List<FormulaValue>>) : FormulaValue {
  init {
    require(rows.isNotEmpty() && rows.first().isNotEmpty()) { "Empty array" }
    require(rows.all { it.size == rows.first().size }) { "Ragged array $rows" }
  }

  val topLeft: FormulaValue
    get() = rows.first().first()

  val height: Int
    get() = rows.size

  val width: Int
    get() = rows.first().size
}

internal fun ArrayValue.hasSizeOf(other: ArrayValue): Boolean =
  height == other.height && width == other.width

enum class FormulaErrorType(val literal: String) {
  Cycle("#CYCLE!"),
  DivByZero("#DIV/0!"),
  Generic("#ERROR!"),
  Name("#NAME?"),
  NotAvailable("#N/A"),
  Num("#NUM!"),
  Ref("#REF!"),
  Spill("#SPILL!"),
  Value("#VALUE!"),
}

// Why a value is an error, so the UI can explain it in the user's language
enum class ErrorReason {
  MissingEquals,
  UnexpectedCharacter,
  UnexpectedToken,
  UnexpectedEnd,
  UnknownErrorLiteral,
  CellRange,
  NumberCoercion,
  WrongArgCount,
  WrongArgType,
  ValueTooLarge,
  ValueTooSmall,
  IntegerExpected,
  NotFinite,
  ArraySizeMismatch,
  UnknownName,
  UnknownFunction,
  UnsupportedFunction,
  NoConditionMet,
  NoDefault,
  DistinctSigns,
  NegativeCount,
  NegativeLength,
  LessThanOne,
  TextTooLong,
  InvalidDate,
  DateOutOfRange,
  InvalidBudgetDimension,
  DecimalsOutOfRange,
  BadMode,
  StartAfterEnd,
  NoValues,
  SelectorTooLarge,
  StartOutOfRange,
  PatternNotFound,
  BadCriterion,
  ValueNotFound,
  CharacterCodeOutOfRange,
  NoText,
  InvalidRegex,
  // The evaluator itself failed, which is a bug rather than a mistake in the formula
  InternalError,
}

// Something the formula did that isn't an error but may be a mistake, e.g. naming a missing query
interface FormulaWarning

value class FormulaResult(val value: FormulaValue, val warnings: List<FormulaWarning>)

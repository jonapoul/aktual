package aktual.budget.formula

// Port of the matching functions in HyperFormula's InformationPlugin, IsEvenPlugin and IsOddPlugin
internal val INFO_FUNCTIONS: Map<String, FormulaFunction> =
  mapOf(
    "ISERROR" to
      formulaFunction(Param(Scalar)) { args -> BooleanValue(args.value(0) is ErrorValue) },
    "ISBLANK" to
      formulaFunction(Param(Scalar)) { args -> BooleanValue(args.value(0) == EmptyValue) },
    "ISNUMBER" to
      formulaFunction(Param(Scalar)) { args -> BooleanValue(args.value(0) is NumberValue) },
    "ISTEXT" to formulaFunction(Param(Scalar)) { args -> BooleanValue(args.value(0) is TextValue) },
    "ISLOGICAL" to
      formulaFunction(Param(Scalar)) { args -> BooleanValue(args.value(0) is BooleanValue) },
    "ISNA" to
      formulaFunction(Param(Scalar)) { args ->
        val value = args.value(0)
        BooleanValue(value is ErrorValue && value.type == NotAvailable)
      },
    "ISREF" to
      formulaFunction(Param(Scalar)) { args ->
        val value = args.value(0)
        BooleanValue(value is ErrorValue && (value.type == Ref || value.type == Cycle))
      },
    "ISEVEN" to formulaFunction(Param(Numeric)) { args -> BooleanValue(args.number(0) % 2 == 0.0) },
    // Negative numbers are never odd, like upstream
    "ISODD" to formulaFunction(Param(Numeric)) { args -> BooleanValue(args.number(0) % 2 == 1.0) },
  )

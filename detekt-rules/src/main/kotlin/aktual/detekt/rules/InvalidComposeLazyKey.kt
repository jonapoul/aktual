package aktual.detekt.rules

import dev.detekt.api.Config
import dev.detekt.api.Entity
import dev.detekt.api.Finding
import dev.detekt.api.RequiresAnalysisApi
import dev.detekt.api.Rule
import org.jetbrains.kotlin.analysis.api.expressions.expressionType
import org.jetbrains.kotlin.analysis.api.session.analyze
import org.jetbrains.kotlin.analysis.api.symbols.KaClassSymbol
import org.jetbrains.kotlin.analysis.api.types.KaClassType
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtLambdaExpression

// Intended for compose LazyColumn items, though it might match others too
internal class InvalidComposeLazyKey(config: Config) :
  Rule(
    config = config,
    description =
      "Lazy list key lambdas should return a primitive type (Int, Long, String, etc.) for stable keys",
  ),
  RequiresAnalysisApi {

  override fun visitCallExpression(expression: KtCallExpression) {
    super.visitCallExpression(expression)

    val keyArg =
      expression.valueArguments.firstOrNull { it.getArgumentName()?.asName?.asString() == "key" }
        ?: return

    val lambda = keyArg.getArgumentExpression() as? KtLambdaExpression ?: return
    val lastStatement = lambda.bodyExpression?.statements?.lastOrNull() ?: return

    analyze(expression) {
      val classType = lastStatement.expressionType as? KaClassType ?: return@analyze
      val fqName = classType.classId.asSingleFqName().asString()

      if (fqName in PRIMITIVE_TYPES) return@analyze
      if ((classType.symbol as? KaClassSymbol)?.classKind == ENUM_CLASS) return@analyze

      report(Finding(entity = Entity.from(keyArg), message = description))
    }
  }

  private companion object {
    val PRIMITIVE_TYPES =
      setOf(
        "kotlin.Boolean",
        "kotlin.Byte",
        "kotlin.Char",
        "kotlin.Double",
        "kotlin.Float",
        "kotlin.Int",
        "kotlin.Long",
        "kotlin.Short",
        "kotlin.String",
      )
  }
}

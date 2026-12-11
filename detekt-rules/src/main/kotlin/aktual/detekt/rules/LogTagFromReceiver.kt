package aktual.detekt.rules

import dev.detekt.api.Config
import dev.detekt.api.Entity
import dev.detekt.api.Finding
import dev.detekt.api.RequiresAnalysisApi
import dev.detekt.api.Rule
import org.jetbrains.kotlin.analysis.api.KaExperimentalApi
import org.jetbrains.kotlin.analysis.api.KaSession
import org.jetbrains.kotlin.analysis.api.components.resolveToCall
import org.jetbrains.kotlin.analysis.api.resolution.KaExplicitReceiverValue
import org.jetbrains.kotlin.analysis.api.resolution.KaFunctionCall
import org.jetbrains.kotlin.analysis.api.resolution.KaImplicitReceiverValue
import org.jetbrains.kotlin.analysis.api.resolution.KaReceiverValue
import org.jetbrains.kotlin.analysis.api.resolution.KaSmartCastedReceiverValue
import org.jetbrains.kotlin.analysis.api.resolution.successfulFunctionCallOrNull
import org.jetbrains.kotlin.analysis.api.resolution.symbol
import org.jetbrains.kotlin.analysis.api.session.analyze
import org.jetbrains.kotlin.analysis.api.symbols.KaClassSymbol
import org.jetbrains.kotlin.analysis.api.types.KaClassType
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.FqName
import org.jetbrains.kotlin.name.Name
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtClassOrObject
import org.jetbrains.kotlin.psi.psiUtil.parents

/**
 * Flags an untagged `log.x { }` call which takes its tag from the receiver of a lambda or function,
 * or from a context parameter, instead of from the class it's written in. For example,
 * `scope.launch { log.d { "hello" } }` is tagged with the name of the coroutine's class.
 *
 * The tag is the name of the outermost class of the nearest receiver, so these aren't reported:
 * - calls in companion objects, nested classes and anonymous objects
 * - receivers nested in the same outermost class as the call
 */
@OptIn(KaExperimentalApi::class)
internal class LogTagFromReceiver(config: Config) :
  Rule(
    config = config,
    description = "Pass a tag to log calls which would otherwise be tagged with a receiver's type",
  ),
  RequiresAnalysisApi {

  override fun visitCallExpression(expression: KtCallExpression) {
    super.visitCallExpression(expression)
    val name = expression.calleeExpression?.text
    if (name !in LOG_FUNCTIONS) return

    analyze(expression) {
      val call = expression.resolveToCall()?.successfulFunctionCallOrNull() ?: return@analyze
      if (call.symbol.callableId?.classId != LOG_CLASS || call.hasTag()) return@analyze

      val subject = call.contextArguments.singleOrNull() ?: return@analyze
      if (isEnclosingClass(subject)) return@analyze

      val type = subject.type as? KaClassType
      if (type != null && type.classId.outermostClassId == outermostClass(expression)) {
        return@analyze
      }

      val typeName = type?.classId?.shortClassName?.asString() ?: subject.type.toString()
      val message = "'log.$name' gets its tag from a '$typeName' receiver, pass a tag explicitly"
      report(Finding(entity = Entity.from(expression), message = message))
    }
  }

  private fun KaFunctionCall<*>.hasTag(): Boolean = valueArgumentMapping.any { [argument, param] ->
    param.name.asString() == "tag" && argument.text != "null"
  }

  context(_: KaSession)
  private fun isEnclosingClass(subject: KaReceiverValue): Boolean =
    when (subject) {
      is KaSmartCastedReceiverValue -> isEnclosingClass(subject.original)
      is KaImplicitReceiverValue -> subject.symbol is KaClassSymbol
      is KaExplicitReceiverValue -> false
    }

  private fun outermostClass(expression: KtCallExpression): ClassId? =
    expression.parents.filterIsInstance<KtClassOrObject>().lastOrNull()?.getClassId()

  private companion object {
    val LOG_FUNCTIONS = setOf("v", "d", "i", "w", "e", "wtf")
    val LOG_CLASS = ClassId(FqName("aktual"), Name.identifier("log"))
  }
}

package aktual.detekt

import aktual.detekt.rules.InjectedRawCoroutineScope
import aktual.detekt.rules.InvalidComposeLazyKey
import aktual.detekt.rules.LogTagFromReceiver
import aktual.detekt.rules.RedundantQualifier
import aktual.detekt.rules.SetMainDispatcher
import aktual.detekt.rules.StringPropName
import aktual.detekt.rules.UnthemedSnackbar
import aktual.detekt.rules.WrappedMaterialImport
import dev.detekt.api.RuleSet
import dev.detekt.api.RuleSetId
import dev.detekt.api.RuleSetProvider

class AktualRuleSetProvider : RuleSetProvider {
  override val ruleSetId: RuleSetId = RuleSetId("aktual")

  override fun instance(): RuleSet =
    RuleSet(
      id = ruleSetId,
      rules =
        listOf(
          ::InjectedRawCoroutineScope,
          ::InvalidComposeLazyKey,
          ::LogTagFromReceiver,
          ::RedundantQualifier,
          ::SetMainDispatcher,
          ::StringPropName,
          ::UnthemedSnackbar,
          ::WrappedMaterialImport,
        ),
    )
}

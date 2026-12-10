package aktual.budget.rules.ui.list

import aktual.budget.model.Condition
import aktual.budget.model.ConditionType
import aktual.budget.model.Field
import aktual.budget.model.Operator
import aktual.budget.model.RuleAction
import aktual.budget.model.RuleId
import aktual.budget.model.ScheduleId
import aktual.budget.rules.domain.NameFetcher
import aktual.budget.rules.domain.Rule
import aktual.budget.rules.ui.LocalNameFetcher
import aktual.budget.rules.vm.list.ListRulesState.Success
import aktual.test.readme.Demo
import aktual.test.readme.Demo.Accounts
import aktual.test.readme.Demo.Categories
import aktual.test.readme.Demo.Payees
import aktual.test.readme.readmeScreenshot
import aktual.theme.DarkColors
import androidx.compose.runtime.CompositionLocalProvider
import kotlin.test.Test
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive

class ReadmeScreenshots {
  @Test
  fun rules() =
    readmeScreenshot("feature_rules", budgetName = Demo.BUDGET_NAME, colors = DarkColors) {
      CompositionLocalProvider(LocalNameFetcher provides IdIsName) {
        ListRulesScaffold(state = Success(RULES), onAction = {})
      }
    }

  // The rules below use names as their IDs
  private object IdIsName : NameFetcher {
    override fun invoke(field: Field, id: String): Flow<String?> = flowOf(id)

    override fun invoke(id: ScheduleId): Flow<String?> = flowOf(id.value)

    override fun invoke(field: Field, ids: List<String>): Flow<JsonArray> =
      flowOf(JsonArray(ids.map(::JsonPrimitive)))
  }

  private companion object {
    val RULES =
      persistentListOf(
        rule(
          "phone",
          payee(Payees.T_MOBILE),
          account(Accounts.BANK_OF_AMERICA),
          amount(IsApprox, -12_000),
          actions = listOf(schedule("Phone bills")),
        ),
        rule(
          "internet",
          payee(Payees.FAST_INTERNET),
          account(Accounts.BANK_OF_AMERICA),
          amount(IsApprox, -14_000),
          actions = listOf(schedule("Internet bill")),
        ),
        rule(
          "groceries",
          condition(
            ImportedPayee,
            Contains,
            JsonPrimitive("kroger"),
            ConditionType.String,
          ),
          actions =
            listOf(
              RuleAction(
                value = JsonPrimitive(Payees.KROGER),
                op = RuleAction.Op.Set,
                field = Description,
                type = Id,
              ),
              RuleAction(
                value = JsonPrimitive(Categories.FOOD),
                op = RuleAction.Op.Set,
                field = Category,
                type = Id,
              ),
            ),
        ),
        rule(
          "mortgage",
          account(Accounts.BANK_OF_AMERICA),
          amount(Is, -120_000),
          actions = listOf(schedule("Mortgage")),
        ),
      )

    fun condition(field: Field, operator: Operator, value: JsonPrimitive, type: ConditionType) =
      Condition(
        field = field,
        operator = operator,
        value = value,
        conditionsOp = And,
        type = type,
      )

    fun payee(name: String) = condition(Payee, Is, JsonPrimitive(name), Id)

    fun account(name: String) = condition(Account, Is, JsonPrimitive(name), Id)

    fun amount(operator: Operator, cents: Long) =
      condition(Amount, operator, JsonPrimitive(cents), ConditionType.Number)

    fun schedule(name: String) = RuleAction(value = JsonPrimitive(name), op = LinkSchedule)

    fun rule(id: String, vararg conditions: Condition, actions: List<RuleAction>) =
      Rule(
        id = RuleId(id),
        stage = Default,
        conditionsOp = And,
        conditions = conditions.asList().toPersistentList(),
        actions = actions.toPersistentList(),
      )
  }
}

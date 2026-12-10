package aktual.budget.schedules.ui.list

import aktual.budget.model.AccountId
import aktual.budget.model.Amount
import aktual.budget.model.AmountOperator
import aktual.budget.model.Operator
import aktual.budget.model.PayeeId
import aktual.budget.model.RuleId
import aktual.budget.model.ScheduleId
import aktual.budget.schedules.domain.Schedule
import aktual.budget.schedules.domain.ScheduleStatus
import aktual.budget.schedules.vm.list.Success
import aktual.test.readme.Demo
import aktual.test.readme.Demo.Accounts
import aktual.test.readme.Demo.Payees
import aktual.test.readme.readmeScreenshot
import aktual.theme.MidnightColors
import kotlin.test.Test
import kotlinx.collections.immutable.persistentListOf
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.plus

class ReadmeScreenshots {
  @Test
  fun schedules() =
    readmeScreenshot("feature_schedules", budgetName = Demo.BUDGET_NAME, colors = MidnightColors) {
      ListSchedulesScaffold(
        state = Success(schedules = SCHEDULES, sort = Default),
        showCompleted = false,
        onAction = {},
      )
    }

  private companion object {
    fun schedule(
      name: String,
      payee: String,
      amount: Double,
      daysFromToday: Int,
      status: ScheduleStatus,
      amountOp: AmountOperator = Operator.IsApprox,
    ): Schedule {
      val date = Demo.Today.plus(DatePeriod(days = daysFromToday))
      return Schedule(
        id = ScheduleId(name),
        name = name,
        ruleId = RuleId(name),
        nextDate = date,
        isCompleted = false,
        postsTransaction = false,
        customUpcomingLength = null,
        payeeId = PayeeId(payee),
        payeeName = payee,
        accountId = AccountId(Accounts.BANK_OF_AMERICA),
        accountName = Accounts.BANK_OF_AMERICA,
        amount = Amount(amount),
        amountOp = amountOp,
        date = date,
        status = status,
      )
    }

    val SCHEDULES =
      persistentListOf(
        schedule("Internet bill", Payees.FAST_INTERNET, -140.0, daysFromToday = -2, Missed),
        schedule("Phone bills", Payees.T_MOBILE, -120.0, daysFromToday = 1, Due),
        schedule("Utilities", Payees.DOMINION_POWER, -95.0, daysFromToday = 6, Upcoming),
        schedule("Water", Payees.EXTRA_WATERY, -45.0, daysFromToday = 12, Scheduled),
        schedule(
          "Mortgage",
          Payees.HOUSY_HOUSE,
          -1_200.0,
          daysFromToday = 17,
          Scheduled,
          amountOp = Operator.Is,
        ),
      )
  }
}

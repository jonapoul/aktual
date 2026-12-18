package aktual.budget.budgeting.ui

import aktual.budget.budgeting.domain.CategoryError
import aktual.budget.budgeting.domain.PastTarget
import aktual.budget.budgeting.domain.TemplateError
import aktual.budget.budgeting.vm.TemplateReport
import aktual.budget.model.Amount
import aktual.core.l10n.Strings
import aktual.core.ui.AktualTheme.colors
import aktual.core.ui.AktualTheme.typography
import aktual.core.ui.ColorParams
import aktual.core.ui.ColorParamsProvider
import aktual.core.ui.Dimens
import aktual.core.ui.HostedSheet
import aktual.core.ui.PreviewWithColorParams
import aktual.core.ui.SheetPage
import aktual.core.ui.formattedString
import aktual.core.ui.stringLong
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontWeight.Companion.Medium
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.util.fastForEach
import kotlinx.collections.immutable.persistentListOf
import kotlinx.datetime.YearMonth

// packages/desktop-client/src/budget/mutations.ts shows these in a notification that stays up
@Composable
internal fun TemplateReportSheet(report: TemplateReport, onDismiss: () -> Unit) =
  HostedSheet(onDismiss = onDismiss) { TemplateReportPage(report) }

@Composable
private fun TemplateReportPage(report: TemplateReport) =
  when (report) {
    is Errors ->
      SheetPage(
        title = Strings.budgetingTemplatesErrors,
        subtitle = Strings.budgetingTemplatesErrorsMessage,
      ) {
        report.errors.fastForEach { ReportItem(it.category, it.error.message()) }
      }

    is PastTargets ->
      SheetPage(
        title = Strings.budgetingTemplatesPast,
        subtitle = Strings.budgetingTemplatesPastMessage,
      ) {
        report.targets.fastForEach { target ->
          val amount = Amount(target.amount).formattedString()
          ReportItem(
            target.category,
            Strings.budgetingTemplatesPastTarget(amount, target.month.stringLong()),
          )
        }
      }
  }

@Composable
private fun ReportItem(category: String, text: String) =
  Column(verticalArrangement = Arrangement.spacedBy(Dimens.Small)) {
    Text(text = category, style = typography.bodyLarge, fontWeight = Medium)
    Text(text = text, style = typography.bodyMedium, color = colors.textTertiary)
  }

@Composable
private fun TemplateError.message(): String =
  when (this) {
    is Unreadable -> Strings.budgetingTemplateErrorUnreadable(line.trim())
    Unsupported -> Strings.budgetingTemplateErrorUnsupported
    is UnknownSchedule -> Strings.budgetingTemplateErrorSchedule(schedule)
    is UnsupportedScheduleRule -> Strings.budgetingTemplateErrorScheduleRule(schedule)
    InvalidInterval -> Strings.budgetingTemplateErrorInterval
    is DifferentPriorities -> Strings.budgetingTemplateErrorPriorities
    is UnknownIncomeCategory -> Strings.budgetingTemplateErrorIncome(category)
    MultipleLimits -> Strings.budgetingTemplateErrorLimits
    WeeklyLimitWithoutStart -> Strings.budgetingTemplateErrorWeeklyLimit
    MultipleSpends -> Strings.budgetingTemplateErrorSpends
    MultipleGoals -> Strings.budgetingTemplateErrorGoals
  }

private val PREVIEW_ERRORS =
  TemplateReport.Errors(
    persistentListOf(
      CategoryError("Food", TemplateError.Unreadable("#template broken", reason = "")),
      CategoryError("Rent", TemplateError.UnknownSchedule("Rent")),
      CategoryError("Savings", TemplateError.UnknownIncomeCategory("Bonus")),
    ),
  )

private val PREVIEW_PAST_TARGETS =
  TemplateReport.PastTargets(
    persistentListOf(
      PastTarget("Holiday", 1_200.0, YearMonth(2026, 1)),
      PastTarget("Car", 450.5, YearMonth(2025, 11)),
    ),
  )

private class TemplateReportProvider :
  ColorParamsProvider<TemplateReport>(PREVIEW_ERRORS, PREVIEW_PAST_TARGETS)

@Preview
@Composable
private fun PreviewTemplateReport(
  @PreviewParameter(TemplateReportProvider::class) params: ColorParams<TemplateReport>,
) = PreviewWithColorParams(params, isModal = true) { TemplateReportPage(report = this) }

package aktual.budget.reports.ui.montecarlo

import aktual.budget.reports.vm.McConfig
import aktual.budget.reports.vm.montecarlo.MonteCarloGraphView
import aktual.budget.reports.vm.montecarlo.MonteCarloResultsView
import aktual.budget.reports.vm.montecarlo.MonteCarloSection
import aktual.budget.reports.vm.montecarlo.RunPercentile
import aktual.core.ui.OnAction

internal sealed interface MonteCarloAction {
  value object NavBack : MonteCarloAction

  value object Save : MonteCarloAction

  value object Revert : MonteCarloAction

  value class Rename(val name: String) : MonteCarloAction

  value class Edit(val transform: (McConfig) -> McConfig) : MonteCarloAction

  value object AddPot : MonteCarloAction

  value class AddInvestmentPhase(val potId: String) : MonteCarloAction

  value object AddIncomeStream : MonteCarloAction

  value object AddContribution : MonteCarloAction

  value object AddLumpSum : MonteCarloAction

  value object AddSpendingPhase : MonteCarloAction

  value object AddTaxBand : MonteCarloAction

  value class SetKeepSurplus(val keep: Boolean) : MonteCarloAction

  value class SetShowTodaysMoney(val show: Boolean) : MonteCarloAction

  value class ToggleSection(val section: MonteCarloSection) : MonteCarloAction

  value class SetResultsView(val view: MonteCarloResultsView) : MonteCarloAction

  value class SetGraphView(val view: MonteCarloGraphView) : MonteCarloAction

  value class SetCashflowPercentile(val percentile: RunPercentile) : MonteCarloAction

  value class SelectRun(val index: Int?) : MonteCarloAction
}

internal fun OnAction<MonteCarloAction>.edit(transform: (McConfig) -> McConfig) =
  invoke(MonteCarloAction.Edit(transform))

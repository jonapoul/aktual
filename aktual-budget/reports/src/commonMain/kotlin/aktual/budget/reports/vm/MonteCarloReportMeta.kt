package aktual.budget.reports.vm

import aktual.budget.model.AccountId
import fallback.serializer.Fallback
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

const val DEFAULT_INFLATION_MEAN = 0.025

// From packages/loot-core/src/types/models/dashboard.ts. Amounts are in minor units, rates and
// percentages are decimal fractions (0.06 = 6%)
@Serializable
data class MonteCarloReportMeta(
  @SerialName("name") val name: String? = null,
  @SerialName("pots") val pots: List<MonteCarloPot>? = null,
  @SerialName("withdrawalStrategy") val withdrawalStrategy: WithdrawalStrategy? = null,
  @SerialName("returnModel") val returnModel: ReturnModel? = null,
  @SerialName("withdrawalRule") val withdrawalRule: WithdrawalRule? = null,
  @SerialName("minimumSpending") val minimumSpending: Long? = null,
  // Renamed to minimumSpending upstream in 26.10.0
  @SerialName("minimumWithdrawal") val minimumWithdrawal: Long? = null,
  @SerialName("spendingPhases") val spendingPhases: List<SpendingPhase>? = null,
  @SerialName("contributions") val contributions: List<Contribution>? = null,
  @SerialName("incomeStreams") val incomeStreams: List<IncomeStream>? = null,
  @SerialName("lumpSums") val lumpSums: List<LumpSum>? = null,
  // Upstream's default, so an explicit null can mean inflation is off
  @SerialName("inflationMean") val inflationMean: Double? = DEFAULT_INFLATION_MEAN,
  @SerialName("inflationStdDev") val inflationStdDev: Double? = null,
  @SerialName("taxModel") val taxModel: TaxModel? = null,
  @SerialName("taxBands") val taxBands: List<TaxBand>? = null,
  @SerialName("currentAge") val currentAge: Int? = null,
  @SerialName("targetAge") val targetAge: Int? = null,
  @SerialName("simulationCount") val simulationCount: Int? = null,
  @SerialName("historicalBlockLength") val historicalBlockLength: Int? = null,
  @SerialName("showTransfers") val showTransfers: Boolean? = null,
) : ReportMeta

@Serializable
value class MonteCarloPot(
  @SerialName("id") val id: String,
  @SerialName("name") val name: String? = null,
  @SerialName("startingBalance") val startingBalance: Long? = null,
  @SerialName("allocationPreset") val allocationPreset: AllocationPreset? = null,
  @SerialName("allocationStocks") val allocationStocks: Double? = null,
  @SerialName("allocationBonds") val allocationBonds: Double? = null,
  @SerialName("allocationCash") val allocationCash: Double? = null,
  @SerialName("expectedReturnMean") val expectedReturnMean: Double? = null,
  @SerialName("returnStdDev") val returnStdDev: Double? = null,
  @SerialName("accessAge") val accessAge: Int? = null,
  @SerialName("accountId") val accountId: AccountId? = null,
  @SerialName("withdrawalTaxRate") val withdrawalTaxRate: Double? = null,
  @SerialName("taxableFraction") val taxableFraction: Double? = null,
  @SerialName("annualFeeFixed") val annualFeeFixed: Long? = null,
  @SerialName("feeAdjustsWithInflation") val feeAdjustsWithInflation: Boolean? = null,
  @SerialName("annualFeeRate") val annualFeeRate: Double? = null,
  @SerialName("isSurplus") val isSurplus: Boolean? = null,
  @SerialName("investmentPhases") val investmentPhases: List<InvestmentPhase>? = null,
)

// MonteCarloInvestmentPhaseMeta: what a pot is invested in from a given age. Missing fields fall
// back to the pot's own
@Serializable
value class InvestmentPhase(
  @SerialName("id") val id: String,
  @SerialName("fromAge") val fromAge: Int? = null,
  @SerialName("transition") val transition: InvestmentTransition? = null,
  @SerialName("allocationPreset") val allocationPreset: AllocationPreset? = null,
  @SerialName("allocationStocks") val allocationStocks: Double? = null,
  @SerialName("allocationBonds") val allocationBonds: Double? = null,
  @SerialName("allocationCash") val allocationCash: Double? = null,
  @SerialName("expectedReturnMean") val expectedReturnMean: Double? = null,
  @SerialName("returnStdDev") val returnStdDev: Double? = null,
  @SerialName("annualFeeFixed") val annualFeeFixed: Long? = null,
  @SerialName("feeAdjustsWithInflation") val feeAdjustsWithInflation: Boolean? = null,
  @SerialName("annualFeeRate") val annualFeeRate: Double? = null,
)

@Serializable
value class WithdrawalRule(
  @SerialName("type") val type: WithdrawalRuleType,
  @SerialName("prosperityTriggerPct") val prosperityTriggerPct: Double? = null,
  @SerialName("prosperityIncreasePct") val prosperityIncreasePct: Double? = null,
  @SerialName("preservationTriggerPct") val preservationTriggerPct: Double? = null,
  @SerialName("preservationCutPct") val preservationCutPct: Double? = null,
  @SerialName("balanceThresholdMultiple") val balanceThresholdMultiple: Double? = null,
  @SerialName("consecutiveYears") val consecutiveYears: Int? = null,
  @SerialName("ratchetIncreasePct") val ratchetIncreasePct: Double? = null,
  @SerialName("floorPct") val floorPct: Double? = null,
  @SerialName("ceilingPct") val ceilingPct: Double? = null,
  @SerialName("upperRateThreshold") val upperRateThreshold: Double? = null,
  @SerialName("upperCutPct") val upperCutPct: Double? = null,
  @SerialName("lowerRateThreshold") val lowerRateThreshold: Double? = null,
  @SerialName("lowerIncreasePct") val lowerIncreasePct: Double? = null,
)

@Serializable
value class SpendingPhase(
  @SerialName("id") val id: String,
  @SerialName("name") val name: String? = null,
  @SerialName("fromAge") val fromAge: Int? = null,
  @SerialName("annualWithdrawal") val annualWithdrawal: Long? = null,
)

@Serializable
value class Contribution(
  @SerialName("id") val id: String,
  @SerialName("name") val name: String? = null,
  @SerialName("potId") val potId: String? = null,
  @SerialName("fromAge") val fromAge: Int? = null,
  @SerialName("toAge") val toAge: Int? = null,
  @SerialName("annualAmount") val annualAmount: Long? = null,
  @SerialName("adjustsWithInflation") val adjustsWithInflation: Boolean? = null,
  @SerialName("sourceIncomeStreamId") val sourceIncomeStreamId: String? = null,
  @SerialName("beforeTax") val beforeTax: Boolean? = null,
)

@Serializable
value class IncomeStream(
  @SerialName("id") val id: String,
  @SerialName("name") val name: String? = null,
  @SerialName("fromAge") val fromAge: Int? = null,
  @SerialName("toAge") val toAge: Int? = null,
  @SerialName("annualAmount") val annualAmount: Long? = null,
  @SerialName("adjustsWithInflation") val adjustsWithInflation: Boolean? = null,
  @SerialName("taxRate") val taxRate: Double? = null,
  @SerialName("taxableFraction") val taxableFraction: Double? = null,
)

// MonteCarloLumpSumMeta: a single withdrawal at an age on top of that year's spending
@Serializable
value class LumpSum(
  @SerialName("id") val id: String,
  @SerialName("name") val name: String? = null,
  @SerialName("age") val age: Int? = null,
  @SerialName("amount") val amount: Long? = null,
  @SerialName("adjustsWithInflation") val adjustsWithInflation: Boolean? = null,
  @SerialName("sourcePotId") val sourcePotId: String? = null,
  @SerialName("taxRate") val taxRate: Double? = null,
  @SerialName("taxableFraction") val taxableFraction: Double? = null,
)

@Serializable
value class TaxBand(
  @SerialName("id") val id: String,
  @SerialName("from") val from: Long? = null,
  @SerialName("rate") val rate: Double? = null,
)

@Serializable
enum class AllocationPreset {
  @SerialName("equity-100") Equity100,
  @SerialName("equity-80") Equity80,
  @SerialName("equity-60") Equity60,
  @SerialName("equity-40") Equity40,
  @SerialName("cash") Cash,
  @SerialName("custom-mix") CustomMix,
  @SerialName("custom") Custom,
  @Fallback Unknown,
}

// How an investment phase takes over from the previous one: switching on the birthday, or gliding
// there from the previous phase's start age
@Serializable
enum class InvestmentTransition {
  @SerialName("at-once") AtOnce,
  @SerialName("gradual") Gradual,
  @Fallback Unknown,
}

@Serializable
enum class WithdrawalStrategy {
  @SerialName("proportional") Proportional,
  @SerialName("sequential") Sequential,
  @SerialName("best-performer") BestPerformer,
  @SerialName("target-mix") TargetMix,
  @Fallback Unknown,
}

@Serializable
enum class ReturnModel {
  @SerialName("normal") Normal,
  @SerialName("historical-bootstrap") HistoricalBootstrap,
  @SerialName("historical-block-bootstrap") HistoricalBlockBootstrap,
  @SerialName("historical-sequence") HistoricalSequence,
  @Fallback Unknown,
}

@Serializable
enum class WithdrawalRuleType {
  @SerialName("none") None,
  @SerialName("guardrails") Guardrails,
  @SerialName("ratcheting") Ratcheting,
  @SerialName("floor-ceiling") FloorCeiling,
  @SerialName("boundaries") Boundaries,
  @Fallback Unknown,
}

@Serializable
enum class TaxModel {
  @SerialName("flat") Flat,
  @SerialName("bands") Bands,
  @Fallback Unknown,
}

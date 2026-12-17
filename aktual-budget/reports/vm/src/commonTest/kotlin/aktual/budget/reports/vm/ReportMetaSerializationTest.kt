package aktual.budget.reports.vm

import aktual.budget.model.AccountId
import aktual.budget.model.CategoryId
import aktual.budget.model.WidgetType
import aktual.test.isEqualToList
import assertk.all
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import assertk.assertions.prop
import kotlin.test.Test
import kotlinx.datetime.Month.JULY
import kotlinx.datetime.Month.OCTOBER
import kotlinx.datetime.YearMonth
import kotlinx.serialization.json.Json

class ReportMetaSerializationTest {
  private val json = Json

  @Test
  fun `TimeFrame parses a full ISO date by truncating to year-month`() {
    // Regression: upstream stores start/end as full dates like "2011-10-05", which used to crash
    // the dashboard because the field is typed as a YearMonth.
    val decoded =
      json.decodeFromString(
        TimeFrame.serializer(),
        """{"start":"2011-10-05","end":"2025-07-31","mode":"static"}""",
      )

    assertThat(decoded.start).isEqualTo(YearMonth(2011, OCTOBER))
    assertThat(decoded.end).isEqualTo(YearMonth(2025, JULY))
    assertThat(decoded.mode).isEqualTo(Static)
  }

  @Test
  fun `TimeFrame parses a plain year-month`() {
    val decoded =
      json.decodeFromString(
        TimeFrame.serializer(),
        """{"start":"2011-10","end":"2025-07","mode":"sliding-window"}""",
      )

    assertThat(decoded.start).isEqualTo(YearMonth(2011, OCTOBER))
    assertThat(decoded.mode).isEqualTo(SlidingWindow)
  }

  @Test
  fun `FormulaReportMeta with a full-date query time frame decodes`() {
    // Mirrors the exact shape from the original crash: a formula query whose nested timeFrame
    // holds full dates.
    val element =
      json.parseToJsonElement(
        """
        {
          "queries": {
            "a": {
              "conditions": [],
              "conditionsOp": "and",
              "timeFrame": {"start":"2011-10-05","end":"2025-07-31","mode":"static"}
            }
          }
        }
        """
          .trimIndent(),
      )

    val decoded = json.decodeFromJsonElement(ReportMeta.serializer(Formula), element)

    val formula = decoded as FormulaReportMeta
    assertThat(formula.queries.getValue("a").timeFrame?.start).isEqualTo(YearMonth(2011, OCTOBER))
    assertThat(formula.queries.getValue("a").conditionsOp).isEqualTo(And)
  }

  @Test
  fun `Unrecognised enum values decode as Unknown`() {
    val timeFrame =
      json.decodeFromString(
        TimeFrame.serializer(),
        """{"start":"2011-10","end":"2025-07","mode":"new-mode"}""",
      )
    assertThat(timeFrame.mode).isEqualTo(Unknown)

    val netWorth =
      json.decodeFromJsonElement(
        ReportMeta.serializer(NetWorth),
        json.parseToJsonElement("""{"mode":"new-mode"}"""),
      )
    assertThat((netWorth as NetWorthReportMeta).mode).isEqualTo(Unknown)
  }

  @Test
  fun `Crossover meta decodes`() {
    val meta =
      decode<CrossoverReportMeta>(
        Crossover,
        """
        {
          "name": "FI",
          "expenseCategoryIds": ["cat-1"],
          "incomeAccountIds": ["acct-1"],
          "timeFrame": {"start":"2024-01","end":"2025-01","mode":"static"},
          "safeWithdrawalRate": 0.04,
          "estimatedReturn": null,
          "projectionType": "hampel",
          "expenseAdjustmentFactor": 1.0
        }
        """
          .trimIndent(),
      )

    assertThat(meta.expenseCategoryIds).isNotNull().isEqualToList(CategoryId("cat-1"))
    assertThat(meta.incomeAccountIds).isNotNull().isEqualToList(AccountId("acct-1"))
    assertThat(meta.safeWithdrawalRate).isEqualTo(0.04)
    assertThat(meta.estimatedReturn).isNull()
    assertThat(meta.projectionType).isEqualTo(Hampel)
  }

  @Test
  fun `Summary meta decodes font size settings`() {
    val meta =
      decode<SummaryReportMeta>(
        Summary,
        """{"name":"S","fontSizeMode":"matched","staticFontSize":32}""",
      )

    assertThat(meta).all {
      prop(SummaryReportMeta::fontSizeMode).isEqualTo(Matched)
      prop(SummaryReportMeta::staticFontSize).isEqualTo(32.0)
    }
  }

  @Test
  fun `Sankey meta decodes`() {
    val meta =
      decode<SankeyReportMeta>(
        Sankey,
        """{"mode":"spent","topNcategories":5,"categorySort":"budget-order","showTransfers":true}""",
      )

    assertThat(meta.mode).isEqualTo(Spent)
    assertThat(meta.topNCategories).isEqualTo(5)
    assertThat(meta.categorySort).isEqualTo(BudgetOrder)
    assertThat(meta.showTransfers).isNotNull().isTrue()
  }

  @Test
  fun `Sankey grouping threshold comes from categoryPercentage`() {
    val meta = decode<SankeyReportMeta>(Sankey, """{"categoryPercentage":2.5}""")

    assertThat(meta.groupingPercentage).isEqualTo(2.5)
  }

  @Test
  fun `Sankey grouping threshold falls back to the old category limit`() {
    fun percentage(json: String) = decode<SankeyReportMeta>(Sankey, json).groupingPercentage

    assertThat(percentage("""{"topNcategories":100000}""")).isEqualTo(NO_SANKEY_GROUPING)
    assertThat(percentage("""{"topNcategories":15}""")).isEqualTo(DEFAULT_SANKEY_GROUPING)
    assertThat(percentage("""{}""")).isEqualTo(DEFAULT_SANKEY_GROUPING)
  }

  @Test
  fun `Balance forecast meta decodes`() {
    val meta =
      decode<BalanceForecastReportMeta>(
        BalanceForecast,
        """{"accounts":["acct-1"],"granularity":"Monthly","source":"tracking-budget"}""",
      )

    assertThat(meta.accounts).isNotNull().isEqualToList(AccountId("acct-1"))
    assertThat(meta.granularity).isEqualTo(Monthly)
    assertThat(meta.source).isEqualTo(TrackingBudget)
  }

  @Test
  fun `Balance forecast y axis base and months from today decode`() {
    val meta =
      decode<BalanceForecastReportMeta>(
        BalanceForecast,
        """{"granularity":"Monthly","yAxisBase":"Zero-Based","monthsFromToday":12}""",
      )

    assertThat(meta.yAxisBase).isEqualTo(ZeroBased)
    assertThat(meta.monthsFromToday).isEqualTo(12)
  }

  @Test
  fun `Balance forecast series decode`() {
    val meta =
      decode<BalanceForecastReportMeta>(
        BalanceForecast,
        """
        {"series":[
          {"id":"a","name":"Checking","accounts":["acct-1"],"conditions":[],"conditionsOp":"and"},
          {"id":"b","name":"All","conditions":[],"conditionsOp":"or"}
        ]}
        """
          .trimIndent(),
      )

    assertThat(meta.series)
      .isEqualTo(
        listOf(
          ForecastSeries(
            id = "a",
            name = "Checking",
            accounts = listOf(AccountId("acct-1")),
            conditionsOp = And,
          ),
          ForecastSeries(id = "b", name = "All", conditionsOp = Or),
        ),
      )
  }

  @Test
  fun `Balance forecast series round trip`() {
    val meta =
      BalanceForecastReportMeta(
        series = listOf(ForecastSeries(id = "a", name = "Card", accounts = listOf(AccountId("x")))),
      )
    val encoded = json.encodeToJsonElement(BalanceForecastReportMeta.serializer(), meta)
    assertThat(json.decodeFromJsonElement(BalanceForecastReportMeta.serializer(), encoded))
      .isEqualTo(meta)
  }

  @Test
  fun `Spending average range decodes each mode`() {
    assertThat(averageRange("""{"mode":"last-n-months","months":6}"""))
      .isEqualTo(SpendingAverageRange.LastMonths(6))
    assertThat(averageRange("""{"mode":"year-to-date"}""")).isEqualTo(YearToDate)
    assertThat(averageRange("""{"mode":"all-time"}""")).isEqualTo(AllTime)
  }

  @Test
  fun `Unsupported spending average ranges fall back to the last 3 months`() {
    assertThat(averageRange("""{"mode":"last-n-months","months":5}""")).isEqualTo(Default)
    assertThat(averageRange("""{"mode":"last-n-months"}""")).isEqualTo(Default)
    assertThat(averageRange("""{"mode":"next-week"}""")).isEqualTo(Default)
  }

  @Test
  fun `Spending meta without an average range decodes`() {
    val meta = decode<SpendingReportMeta>(Spending, """{"name":"Spending","mode":"average"}""")
    assertThat(meta.averageRange).isNull()
  }

  @Test
  fun `Spending average range round trips`() {
    val meta = SpendingReportMeta(averageRange = SpendingAverageRange.LastMonths(12))
    val encoded = json.encodeToJsonElement(SpendingReportMeta.serializer(), meta)
    assertThat(json.decodeFromJsonElement(SpendingReportMeta.serializer(), encoded)).isEqualTo(meta)
  }

  @Test
  fun `Age of money meta decodes`() {
    val meta = decode<AgeOfMoneyReportMeta>(AgeOfMoney, """{"name":"AoM","granularity":"weekly"}""")

    assertThat(meta.name).isEqualTo("AoM")
    assertThat(meta.granularity).isEqualTo(Weekly)
  }

  @Test
  fun `Monte Carlo meta decodes`() {
    val meta =
      decode<MonteCarloReportMeta>(
        MonteCarlo,
        """
        {
          "pots": [
            {"id":"p1","startingBalance":1000000,"allocationPreset":"equity-80","accountId":null}
          ],
          "withdrawalStrategy": "target-mix",
          "returnModel": "historical-bootstrap",
          "withdrawalRule": {"type":"guardrails","prosperityTriggerPct":0.2},
          "spendingPhases": [{"id":"s1","fromAge":null,"annualWithdrawal":40000}],
          "contributions": [{"id":"c1","potId":"p1","annualAmount":500}],
          "incomeStreams": [{"id":"i1","fromAge":67,"taxRate":0.2}],
          "inflationMean": null,
          "taxModel": "bands",
          "taxBands": [{"id":"t1","from":1257000,"rate":0.2}],
          "currentAge": 40,
          "targetAge": 95,
          "simulationCount": 1000
        }
        """
          .trimIndent(),
      )

    val pot = meta.pots.orEmpty().single()
    assertThat(pot.startingBalance).isEqualTo(1000000L)
    assertThat(pot.allocationPreset).isEqualTo(Equity80)
    assertThat(pot.accountId).isNull()
    assertThat(meta.withdrawalStrategy).isEqualTo(TargetMix)
    assertThat(meta.returnModel).isEqualTo(HistoricalBootstrap)
    assertThat(meta.withdrawalRule?.type).isEqualTo(Guardrails)
    assertThat(meta.taxModel).isEqualTo(Bands)
    assertThat(meta.taxBands.orEmpty().single().from).isEqualTo(1257000L)
    assertThat(meta.targetAge).isEqualTo(95)
    assertThat(meta.inflationMean).isNull()
  }

  @Test
  fun `Monte Carlo inflation defaults when missing`() {
    val meta = decode<MonteCarloReportMeta>(MonteCarlo, "{}")
    assertThat(meta.inflationMean).isEqualTo(0.025)
  }

  @Test
  fun `Monte Carlo legacy minimumWithdrawal feeds minimum spending`() {
    val meta = decode<MonteCarloReportMeta>(MonteCarlo, """{"minimumWithdrawal": 100000}""")
    assertThat(meta.toConfig().minimumSpending).isEqualTo(100_000.0)
  }

  private fun averageRange(range: String) =
    decode<SpendingReportMeta>(Spending, """{"averageRange":$range}""").averageRange

  private inline fun <reified T : ReportMeta> decode(type: WidgetType, string: String): T =
    json.decodeFromJsonElement(ReportMeta.serializer(type), json.parseToJsonElement(string)) as T
}

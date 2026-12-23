package aktual.test

import aktual.about.vm.AboutViewModel
import aktual.about.vm.LicensesViewModel
import aktual.account.vm.BootstrapViewModel
import aktual.account.vm.ChangePasswordViewModel
import aktual.account.vm.LoginViewModel
import aktual.account.vm.ServerUrlViewModel
import aktual.apilog.ApiCallId
import aktual.apilog.vm.ApiCallFilters
import aktual.apilog.vm.ApiCallViewModel
import aktual.apilog.vm.ApiCallsViewModel
import aktual.apilog.vm.ApiStatsViewModel
import aktual.budget.accounts.vm.CreateAccountViewModel
import aktual.budget.apikeys.vm.ApiKeysViewModel
import aktual.budget.banksync.vm.BankSyncViewModel
import aktual.budget.banksync.vm.link.LinkBankAccountViewModel
import aktual.budget.banksync.vm.settings.BankSyncSettingsViewModel
import aktual.budget.budgeting.vm.BudgetViewModel
import aktual.budget.home.vm.HomeViewModel
import aktual.budget.list.vm.CreateBudgetViewModel
import aktual.budget.list.vm.ListBudgetsViewModel
import aktual.budget.navrail.vm.BudgetNavRailViewModel
import aktual.budget.navrail.vm.ExportBudgetViewModel
import aktual.budget.navrail.vm.MissingBudgetViewModel
import aktual.budget.navrail.vm.UploadBudgetViewModel
import aktual.budget.payees.vm.edit.EditPayeeViewModel
import aktual.budget.payees.vm.list.ListPayeesViewModel
import aktual.budget.payees.vm.locations.ListPayeeLocationsViewModel
import aktual.budget.payees.vm.locations.SearchPayeeLocationsViewModel
import aktual.budget.reports.vm.choosetype.ChooseReportTypeViewModel
import aktual.budget.reports.vm.dashboard.ReportsDashboardViewModel
import aktual.budget.reports.vm.montecarlo.MonteCarloViewModel
import aktual.budget.reports.vm.report.CustomReportViewModel
import aktual.budget.reports.vm.report.FormulaReportViewModel
import aktual.budget.reports.vm.report.NewCustomReportViewModel
import aktual.budget.reports.vm.report.ReportViewModel
import aktual.budget.rules.vm.edit.EditRuleViewModel
import aktual.budget.rules.vm.list.ListRulesViewModel
import aktual.budget.schedules.vm.list.ListSchedulesViewModel
import aktual.budget.sync.vm.SyncBudgetViewModel
import aktual.budget.tags.vm.edit.EditTagViewModel
import aktual.budget.tags.vm.list.ListTagsViewModel
import aktual.budget.transactions.vm.TransactionsViewModel
import aktual.budget.transactions.vm.edit.EditTransactionTarget
import aktual.budget.transactions.vm.edit.EditTransactionViewModel
import aktual.core.model.CrashFile
import aktual.crashes.vm.CrashPromptViewModel
import aktual.crashes.vm.CrashReportViewModel
import aktual.crashes.vm.CrashReportsViewModel
import aktual.metrics.vm.MetricsViewModel
import aktual.prefs.vm.advanced.AdvancedSettingsViewModel
import aktual.prefs.vm.amounts.AmountSettingsViewModel
import aktual.prefs.vm.appicon.AppIconSettingsViewModel
import aktual.prefs.vm.bars.BarSettingsViewModel
import aktual.prefs.vm.certificates.TrustedCertificatesSettingsViewModel
import aktual.prefs.vm.dates.DateSettingsViewModel
import aktual.prefs.vm.diagnostics.DiagnosticsSettingsViewModel
import aktual.prefs.vm.dialogs.DialogSettingsViewModel
import aktual.prefs.vm.experimental.ExperimentalSettingsViewModel
import aktual.prefs.vm.format.FormatSettingsViewModel
import aktual.prefs.vm.inspect.InspectThemeViewModel
import aktual.prefs.vm.inspect.search.SearchThemeViewModel
import aktual.prefs.vm.root.SettingsViewModel
import aktual.prefs.vm.search.SearchSettingsViewModel
import aktual.prefs.vm.security.SecuritySettingsViewModel
import aktual.prefs.vm.systemui.SystemUiSettingsViewModel
import aktual.prefs.vm.theme.ThemeSettingsViewModel
import aktual.prefs.vm.transactions.TransactionSettingsViewModel
import aktual.prefs.vm.updates.UpdateSettingsViewModel
import aktual.theme.DarkColors
import aktual.updates.vm.NightlyUpdateViewModel
import aktual.users.vm.UserAccessViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.SAVED_STATE_REGISTRY_OWNER_KEY
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.VIEW_MODEL_STORE_OWNER_KEY
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.Companion.VIEW_MODEL_KEY
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.enableSavedStateHandles
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.MutableCreationExtras
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import assertk.assertThat
import assertk.assertions.isInstanceOf
import assertk.assertions.isNotNull
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import logcat.LogcatLogger
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toOkioPath

/** To be implemented for each target - makes sure VMs are bound as expected to DI graph */
abstract class ViewModelSmokeTest<G : TestAppGraph> {
  protected lateinit var rootDir: Path
  protected lateinit var appGraph: G
  protected var viewModel: ViewModel? = null

  @BeforeTest
  fun before() {
    optionallySkip()
    rootDir = createTempDirectory().toOkioPath()
    appGraph = buildGraph()
    with(appGraph.runLevelController) {
      init(listOf(appGraph))
      onServerChosen(SERVER_URL)
      onLoggedIn(LOGIN_TOKEN)
      onBudget(BUDGET_ID, DB_METADATA)
    }
  }

  @AfterTest
  fun after() {
    // cancel viewModelScope before after() deletes the temp dir, to avoid SQLITE_CANTOPEN
    // from background coroutines that outlive the test
    viewModel?.viewModelScope?.let(::cancelViewModelScope)

    LogcatLogger.uninstall()
    appGraph.close()
    FileSystem.SYSTEM.deleteRecursively(rootDir)

    // platform hook: runs after graph teardown so platforms can drain pending async work
    // (e.g. Android needs to idle the main looper to avoid multiple-DataStore errors)
    afterPlatformCleanup()
  }

  protected abstract fun buildGraph(): G

  protected open fun afterPlatformCleanup() = Unit

  protected open fun cancelViewModelScope(scope: CoroutineScope) = scope.cancel()

  protected open fun optionallySkip() = Unit

  @Test fun about() = testSavedStateVM<AboutViewModel>()

  @Test fun crashPrompt() = testVm<CrashPromptViewModel>()

  @Test
  fun apiCalls() =
    testAssistedVM<ApiCallsViewModel, ApiCallsViewModel.Factory> { create(ApiCallFilters()) }

  @Test fun apiStats() = testVm<ApiStatsViewModel>()

  @Test
  fun apiCall() =
    testAssistedVM<ApiCallViewModel, ApiCallViewModel.Factory> { create(ApiCallId(1)) }

  @Test fun crashReports() = testVm<CrashReportsViewModel>()

  @Test
  fun crashReport() =
    testAssistedVM<CrashReportViewModel, CrashReportViewModel.Factory> {
      create(CrashFile("crash-20261018-120000-000.txt"))
    }

  @Test fun apiKeys() = testVm<ApiKeysViewModel>()

  @Test fun userAccess() = testVm<UserAccessViewModel>()

  @Test fun bankSync() = testVm<BankSyncViewModel>()

  @Test
  fun bankSyncSettings() =
    testAssistedVM<BankSyncSettingsViewModel, BankSyncSettingsViewModel.Factory> {
      create(ACCOUNT_ID)
    }

  @Test fun budgetList() = testVm<ListBudgetsViewModel>()

  @Test fun createBudget() = testVm<CreateBudgetViewModel>()

  @Test fun budgetNavRail() = testVm<BudgetNavRailViewModel>()

  @Test fun createAccount() = testVm<CreateAccountViewModel>()

  @Test fun exportBudget() = testVm<ExportBudgetViewModel>()

  @Test fun formatSettings() = testVm<FormatSettingsViewModel>()

  @Test fun home() = testVm<HomeViewModel>()

  @Test fun licenses() = testVm<LicensesViewModel>()

  @Test
  fun linkBankAccount() =
    testAssistedVM<LinkBankAccountViewModel, LinkBankAccountViewModel.Factory> {
      create(ACCOUNT_ID)
    }

  @Test fun listPayees() = testVm<ListPayeesViewModel>()

  @Test fun listPayeeLocations() = testVm<ListPayeeLocationsViewModel>()

  @Test fun listSchedules() = testVm<ListSchedulesViewModel>()

  @Test fun listTags() = testVm<ListTagsViewModel>()

  @Test fun bootstrap() = testVm<BootstrapViewModel>()

  @Test fun login() = testVm<LoginViewModel>()

  @Test fun metrics() = testVm<MetricsViewModel>()

  @Test fun missingBudget() = testVm<MissingBudgetViewModel>()

  @Test fun password() = testVm<ChangePasswordViewModel>()

  @Test fun reportDashboard() = testVm<ReportsDashboardViewModel>()

  @Test fun searchPayeeLocations() = testSavedStateVM<SearchPayeeLocationsViewModel>()

  @Test fun searchSettings() = testSavedStateVM<SearchSettingsViewModel>()

  @Test fun settings() = testVm<SettingsViewModel>()

  @Test fun uploadBudget() = testVm<UploadBudgetViewModel>()

  @Test fun securitySettings() = testVm<SecuritySettingsViewModel>()

  @Test fun trustedCertificatesSettings() = testVm<TrustedCertificatesSettingsViewModel>()

  @Test fun systemUiSettings() = testVm<SystemUiSettingsViewModel>()

  @Test fun updateSettings() = testVm<UpdateSettingsViewModel>()

  @Test fun diagnosticsSettings() = testVm<DiagnosticsSettingsViewModel>()

  @Test fun nightlyUpdate() = testVm<NightlyUpdateViewModel>()

  @Test fun appIconSettings() = testVm<AppIconSettingsViewModel>()

  @Test fun amountSettings() = testVm<AmountSettingsViewModel>()

  @Test fun barSettings() = testVm<BarSettingsViewModel>()

  @Test fun dialogSettings() = testVm<DialogSettingsViewModel>()

  @Test fun dateSettings() = testVm<DateSettingsViewModel>()

  @Test fun advancedSettings() = testVm<AdvancedSettingsViewModel>()

  @Test fun experimentalSettings() = testVm<ExperimentalSettingsViewModel>()

  @Test fun transactionSettings() = testVm<TransactionSettingsViewModel>()

  @Test fun themeSettings() = testVm<ThemeSettingsViewModel>()

  @Test fun url() = testVm<ServerUrlViewModel>()

  @Test
  fun reportList() =
    testAssistedVM<ChooseReportTypeViewModel, ChooseReportTypeViewModel.Factory> {
      create(DASHBOARD_PAGE_ID)
    }

  @Test
  fun report() = testAssistedVM<ReportViewModel, ReportViewModel.Factory> { create(WIDGET_ID) }

  @Test
  fun formulaReport() =
    testAssistedVM<FormulaReportViewModel, FormulaReportViewModel.Factory> { create(WIDGET_ID) }

  @Test
  fun customReport() =
    testAssistedVM<CustomReportViewModel, CustomReportViewModel.Factory> { create(WIDGET_ID) }

  @Test
  fun newCustomReport() =
    testAssistedVM<NewCustomReportViewModel, NewCustomReportViewModel.Factory> {
      create(DASHBOARD_PAGE_ID)
    }

  @Test
  fun monteCarlo() =
    testAssistedVM<MonteCarloViewModel, MonteCarloViewModel.Factory> { create(WIDGET_ID) }

  @Test fun budget() = testAssistedVM<BudgetViewModel, BudgetViewModel.Factory> { create(null) }

  @Test
  fun editPayee() =
    testAssistedVM<EditPayeeViewModel, EditPayeeViewModel.Factory> { create(PAYEE_ID) }

  @Test fun editTag() = testAssistedVM<EditTagViewModel, EditTagViewModel.Factory> { create(null) }

  @Test
  fun syncBudget() =
    testAssistedVM<SyncBudgetViewModel, SyncBudgetViewModel.Factory> { create(BUDGET_ID) }

  @Test
  fun transactions() =
    testAssistedVM<TransactionsViewModel, TransactionsViewModel.Factory> {
      create(TRANSACTIONS_SPEC)
    }

  @Test
  fun editTransaction() =
    testAssistedVM<EditTransactionViewModel, EditTransactionViewModel.Factory> {
      create(EditTransactionTarget.Existing(TRANSACTION_ID), SavedStateHandle())
    }

  @Test
  fun createTransaction() =
    testAssistedVM<EditTransactionViewModel, EditTransactionViewModel.Factory> {
      create(EditTransactionTarget.New(), SavedStateHandle())
    }

  @Test
  fun listRules() =
    testAssistedVM<ListRulesViewModel, ListRulesViewModel.Factory> {
      create(null, SavedStateHandle())
    }

  @Test
  fun inspectTheme() =
    testAssistedVM<InspectThemeViewModel, InspectThemeViewModel.Factory> { create(DarkColors.id) }

  @Test
  fun searchTheme() =
    testAssistedVM<SearchThemeViewModel, SearchThemeViewModel.Factory> { create(DarkColors.id) }

  @Test
  fun editRule() =
    testAssistedVM<EditRuleViewModel, EditRuleViewModel.Factory> { create(RULE_ID, null) }

  protected inline fun <reified VM : ViewModel> testVm() = runTest {
    val viewModelFactory = appGraph.runLevelState.viewModelFactory().first()
    viewModel = viewModelFactory.create(VM::class, Empty)
    assertThat(viewModel).isNotNull().isInstanceOf(VM::class)
  }

  protected inline fun <reified VM : ViewModel> testSavedStateVM() = runTest {
    val viewModelFactory = appGraph.runLevelState.viewModelFactory().first()
    viewModel = viewModelFactory.create(modelClass = VM::class, extras = savedStateCreationExtras())
    assertThat(viewModel).isNotNull().isInstanceOf(VM::class)
  }

  protected inline fun <
    reified VM : ViewModel,
    reified F : ManualViewModelAssistedFactory,
  > testAssistedVM(crossinline build: F.() -> VM) = runTest {
    val viewModelFactory = appGraph.runLevelState.viewModelFactory().first()
    val factory = viewModelFactory.createManuallyAssistedFactory(F::class)
    assertThat(factory)
      .isNotNull()
      .transform { provider -> provider() }
      .isInstanceOf<F>()
      .transform { f -> f.build().also { viewModel = it } }
      .isInstanceOf(VM::class)
  }

  protected fun savedStateCreationExtras(): CreationExtras {
    val owner = TestSavedStateOwner().apply { enableSavedStateHandles() }
    return MutableCreationExtras().apply {
      this[SAVED_STATE_REGISTRY_OWNER_KEY] = owner
      this[VIEW_MODEL_STORE_OWNER_KEY] = owner
      this[VIEW_MODEL_KEY] = "smoke-test"
    }
  }

  private class TestSavedStateOwner : SavedStateRegistryOwner, ViewModelStoreOwner {
    override val lifecycle: Lifecycle
      field = LifecycleRegistry.createUnsafe(this)

    private val controller =
      SavedStateRegistryController.create(this).apply { performRestore(null) }

    override val savedStateRegistry: SavedStateRegistry
      get() = controller.savedStateRegistry

    override val viewModelStore = ViewModelStore()
  }
}

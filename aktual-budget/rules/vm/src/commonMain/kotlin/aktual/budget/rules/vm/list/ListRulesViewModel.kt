package aktual.budget.rules.vm.list

import aktual.budget.model.PayeeId
import aktual.budget.model.RuleId
import aktual.budget.rules.domain.NameFetcher
import aktual.budget.rules.domain.Rule
import aktual.budget.rules.domain.RulesLoader
import aktual.budget.rules.domain.RulesWriter
import aktual.budget.rules.domain.TransactionRule
import aktual.budget.rules.domain.payeeIds
import aktual.budget.rules.vm.RuleSearchText
import aktual.budget.rules.vm.list.ListRulesState.Empty
import aktual.budget.rules.vm.list.ListRulesState.Failure
import aktual.budget.rules.vm.list.ListRulesState.Loading
import aktual.budget.rules.vm.list.ListRulesState.Success
import aktual.di.BudgetScope
import aktual.di.ViewModelContext
import aktual.di.newScope
import aktual.log
import alakazam.kotlin.requireMessage
import androidx.compose.runtime.Stable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Stable
@AssistedInject
class ListRulesViewModel
internal constructor(
  @Assisted initialPayee: PayeeId?,
  @Assisted private val savedState: SavedStateHandle,
  loader: RulesLoader,
  private val writer: RulesWriter,
  private val searchText: RuleSearchText,
  val nameFetcher: NameFetcher,
  viewModelContext: ViewModelContext,
) : ViewModel(viewModelContext.newScope()) {
  @AssistedFactory
  @ManualViewModelAssistedFactoryKey
  @ContributesIntoMap(BudgetScope::class)
  fun interface Factory : ManualViewModelAssistedFactory {
    fun create(
      @Assisted initialPayee: PayeeId?,
      @Assisted savedState: SavedStateHandle,
    ): ListRulesViewModel
  }

  init {
    // Only the first time, so clearing the filter survives process death
    if (KEY_PAYEE !in savedState) savedState[KEY_PAYEE] = initialPayee?.value
  }

  val query: StateFlow<String> = savedState.getStateFlow(KEY_QUERY, initialValue = "")

  private val payee: StateFlow<PayeeId?> =
    savedState
      .getStateFlow<String?>(KEY_PAYEE, initialValue = null)
      .map { it?.let(::PayeeId) }
      .stateIn(viewModelScope, Eagerly, initialValue = null)

  // The name of the payee the list is filtered to, or null when there's no filter
  val payeeName: StateFlow<String?> =
    payee
      .flatMapLatest { id ->
        if (id == null) flowOf(null) else nameFetcher(Payee, id.value).map { it.orEmpty() }
      }
      .stateIn(viewModelScope, Eagerly, initialValue = null)

  private val retries = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

  val state: StateFlow<ListRulesState> =
    retries
      .onStart { emit(Unit) }
      .flatMapLatest {
        combine(query, payee, searchableRules(loader), ::filter)
          .filterNotNull()
          .onStart<ListRulesState> { emit(Loading) }
          .catch { e ->
            log.e(e) { "Failed loading all rules" }
            emit(Failure(e.requireMessage()))
          }
      }
      .stateIn(viewModelScope, Eagerly, initialValue = Loading)

  fun retry() {
    retries.tryEmit(Unit)
  }

  fun setQuery(query: String) {
    savedState[KEY_QUERY] = query
  }

  fun clearPayee() {
    savedState[KEY_PAYEE] = null
  }

  fun delete(id: RuleId) {
    viewModelScope.launch { writer.delete(id) }
  }

  // Resolving the text looks up names for every rule, so it only happens while there's a query,
  // once per load rather than on every keystroke
  private fun searchableRules(loader: RulesLoader): Flow<SearchableRules> =
    query
      .map { it.isNotBlank() }
      .distinctUntilChanged()
      .flatMapLatest { searching ->
        loader.observe().mapLatest { rules ->
          val searchable = rules.map { rule ->
            val text = if (searching) searchText.of(rule) else ""
            SearchableRule(rule, text, rule.toTransactionRule().payeeIds())
          }
          SearchableRules(searchable, hasText = searching)
        }
      }

  // Null while the text for a new query is still loading, so the list doesn't flash empty
  private fun filter(
    query: String,
    payee: PayeeId?,
    searchable: SearchableRules,
  ): ListRulesState? {
    val rules = searchable.rules
    if (rules.isEmpty()) return Empty
    val trimmed = query.trim()
    if (trimmed.isNotEmpty() && !searchable.hasText) return null
    val matching =
      rules
        .filter {
          (payee == null || payee in it.payees) && it.text.contains(trimmed, ignoreCase = true)
        }
        .map { it.rule }
    return Success(matching.toImmutableList(), trimmed)
  }

  private fun Rule.toTransactionRule() =
    TransactionRule(id = id, conditions = conditions, actions = actions)

  private data class SearchableRule(val rule: Rule, val text: String, val payees: Set<PayeeId>)

  private data class SearchableRules(val rules: List<SearchableRule>, val hasText: Boolean)

  companion {
    private const val KEY_QUERY = "query"
    private const val KEY_PAYEE = "payee"
  }
}

package aktual.budget.tags.vm.list

import aktual.budget.db.BudgetDatabase
import aktual.budget.db.dao.PreferencesDao
import aktual.budget.db.dao.TagsDao
import aktual.budget.db.dao.TransactionDao
import aktual.budget.model.LocalChange
import aktual.budget.model.MessageValue
import aktual.budget.model.SyncedPrefKey.Global.ShowHiddenTags
import aktual.budget.model.TagId
import aktual.budget.model.TagSort
import aktual.budget.tags.vm.hideTag
import aktual.budget.tags.vm.insertTag
import aktual.budget.utils.BudgetSync
import aktual.di.BudgetCoroutineScope
import aktual.prefs.TagPreferences
import aktual.prefs.TagPreferencesImpl
import aktual.test.TestBudgetSync
import aktual.test.buildPreferences
import aktual.test.runDatabaseTest
import aktual.test.unconfinedViewModelContext
import alakazam.test.TestCoroutineContexts
import alakazam.test.standardDispatcher
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.viewModelScope
import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.containsExactlyInAnyOrder
import assertk.assertions.extracting
import assertk.assertions.hasSize
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.prop
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import org.junit.Test

class ListTagsViewModelTest {
  @Test
  fun `Loads and maps tags from the database`() = runDatabaseTest { scope ->
    // given a couple of tags - one with an explicit hex color, one with neither color nor
    // description
    insertTag(
      id = "groceries-id",
      tag = "groceries",
      color = "#aabbcc",
      description = "Weekly food shopping",
    )
    insertTag(id = "rent-id", tag = "rent")

    // when the VM loads
    val viewModel = createViewModel(scope)

    // then the state settles on the mapped tags
    viewModel.state.test {
      assertThat(awaitLoaded())
        .isInstanceOf(Success::class)
        .prop(Success::tags)
        .containsExactlyInAnyOrder(
          TagItem(
            id = TagId("groceries-id"),
            tag = "groceries",
            color = Color(0xFFAABBCC),
            description = "Weekly food shopping",
            hidden = false,
            numTransactions = 0,
          ),
          TagItem(
            id = TagId("rent-id"),
            tag = "rent",
            color = null,
            description = "",
            hidden = false,
            numTransactions = 0,
          ),
        )
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun `Empty database yields the empty state`() = runDatabaseTest { scope ->
    // when the VM loads with no tags in the database
    val viewModel = createViewModel(scope)

    // then we get the empty state rather than a failure
    viewModel.state.test {
      assertThat(awaitLoaded()).isEqualTo(Empty)
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun `Delete tombstones the tag and emits an event`() = runDatabaseTest { scope ->
    insertTag(id = "groceries-id", tag = "groceries")
    insertTag(id = "rent-id", tag = "rent")

    val sync = TestBudgetSync()
    val viewModel = createViewModel(scope, sync)

    // wait for the initial load with both tags
    viewModel.state.test {
      assertThat(awaitLoaded()).isInstanceOf(Success::class).prop(Success::tags).hasSize(2)
      cancelAndIgnoreRemainingEvents()
    }

    // deleting one tag emits a confirmation event carrying the removed item
    viewModel.events.test {
      viewModel.delete(TagId("groceries-id"))
      val event = assertThat(awaitItem()).isInstanceOf(ListTagsEvent.Deleted::class)
      event.prop(ListTagsEvent.Deleted::item).prop(TagItem::tag).isEqualTo("groceries")
    }

    // a tombstone change was queued for sync
    assertThat(sync.changes)
      .extracting(LocalChange::row, LocalChange::column)
      .containsExactly("groceries-id" to "tombstone")
  }

  @Test
  fun `Undo untombstones a deleted tag`() = runDatabaseTest { scope ->
    insertTag(id = "groceries-id", tag = "groceries")
    insertTag(id = "rent-id", tag = "rent")

    val sync = TestBudgetSync()
    val viewModel = createViewModel(scope, sync)

    // wait for the initial load with both tags
    viewModel.state.test {
      assertThat(awaitLoaded()).isInstanceOf(Success::class).prop(Success::tags).hasSize(2)
      cancelAndIgnoreRemainingEvents()
    }

    // delete the first tag, capturing the event we'd hand back to undo
    lateinit var deleted: TagItem
    viewModel.events.test {
      viewModel.delete(TagId("groceries-id"))
      val event = awaitItem()
      assertThat(event).isInstanceOf(ListTagsEvent.Deleted::class)
      deleted = (event as Deleted).item
    }

    viewModel.undoDelete(deleted)
    scope.advanceUntilIdle()

    // the delete tombstone and its reversal were both queued for sync
    assertThat(sync.changes)
      .extracting(LocalChange::row, LocalChange::column, LocalChange::value)
      .containsExactly(
        Triple("groceries-id", "tombstone", MessageValue.Number(1)),
        Triple("groceries-id", "tombstone", MessageValue.Number(0)),
      )
  }

  @Test
  fun `Delete failure emits a DeleteFailed event and keeps the tag`() = runDatabaseTest { scope ->
    insertTag(id = "groceries-id", tag = "groceries")

    val viewModel = createViewModel(scope, sync = FailingSyncController())

    // wait for the initial load
    viewModel.state.test {
      assertThat(awaitLoaded()).isInstanceOf(Success::class).prop(Success::tags).hasSize(1)
      cancelAndIgnoreRemainingEvents()
    }

    // a failing sync surfaces a DeleteFailed event rather than failing silently
    viewModel.events.test {
      viewModel.delete(TagId("groceries-id"))
      assertThat(awaitItem()).isEqualTo(ListTagsEvent.DeleteFailed("groceries"))
    }

    // and the tag is still present since the delete didn't go through
    viewModel.state.test {
      assertThat(awaitItem())
        .isInstanceOf(Success::class)
        .prop(Success::tags)
        .extracting(TagItem::tag)
        .containsExactly("groceries")
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun `Undo failure emits a RestoreFailed event and doesn't re-insert the tag`() =
    runDatabaseTest { scope ->
      insertTag(id = "rent-id", tag = "rent")

      val viewModel = createViewModel(scope, sync = FailingSyncController())

      // wait for the initial load
      viewModel.state.test {
        assertThat(awaitLoaded()).isInstanceOf(Success::class).prop(Success::tags).hasSize(1)
        cancelAndIgnoreRemainingEvents()
      }

      // a failing sync while undoing surfaces a RestoreFailed event rather than failing silently
      val deleted =
        TagItem(
          id = TagId("groceries-id"),
          tag = "groceries",
          color = null,
          description = "",
          hidden = false,
          numTransactions = 0,
        )
      viewModel.events.test {
        viewModel.undoDelete(deleted)
        assertThat(awaitItem()).isEqualTo(ListTagsEvent.RestoreFailed("groceries"))
      }

      // and the tag wasn't re-inserted since the restore didn't go through
      viewModel.state.test {
        assertThat(awaitItem())
          .isInstanceOf(Success::class)
          .prop(Success::tags)
          .extracting(TagItem::tag)
          .containsExactly("rent")
        cancelAndIgnoreRemainingEvents()
      }
    }

  @Test
  fun `Sorts alphabetically by name ascending by default`() = runDatabaseTest { scope ->
    insertTag(id = "rent-id", tag = "rent")
    insertTag(id = "apple-id", tag = "apple")
    insertTag(id = "mango-id", tag = "Mango")

    val viewModel = createViewModel(scope)

    viewModel.state.test {
      val success = awaitLoaded() as Success
      // case-insensitive A-Z, regardless of insertion order
      assertThat(success)
        .prop(Success::tags)
        .extracting(TagItem::tag)
        .containsExactly("apple", "Mango", "rent")
      assertThat(success.sort).isEqualTo(TagSort(Name, Ascending))
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun `setSort persists the choice and re-sorts the list`() = runDatabaseTest { scope ->
    insertTag(id = "apple-id", tag = "apple")
    insertTag(id = "rent-id", tag = "rent")

    val preferences = TagPreferencesImpl(scope.buildPreferences())
    val viewModel = createViewModel(scope, preferences = preferences)

    viewModel.state.test {
      // starts ascending
      assertThat(awaitLoaded() as Success)
        .prop(Success::tags)
        .extracting(TagItem::tag)
        .containsExactly("apple", "rent")

      // switching to descending flips the order
      viewModel.setSort(TagSort(Name, Descending))
      var success = awaitItem() as Success
      while (success.sort.direction != Descending) {
        success = awaitItem() as Success
      }
      assertThat(success)
        .prop(Success::tags)
        .extracting(TagItem::tag)
        .containsExactly("rent", "apple")
      cancelAndIgnoreRemainingEvents()
    }

    // and the choice is remembered
    assertThat(preferences.sortField.get()).isEqualTo(Name)
    assertThat(preferences.sortDirection.get()).isEqualTo(Descending)
  }

  @Test
  fun `Undo still restores the tag after the screen has gone`() = runDatabaseTest { scope ->
    insertTag(id = "groceries-id", tag = "groceries")
    val sync = TestBudgetSync()
    val viewModel = createViewModel(scope, sync)
    viewModel.state.test {
      assertThat(awaitLoaded()).isInstanceOf(Success::class)
      cancelAndIgnoreRemainingEvents()
    }
    lateinit var deleted: TagItem
    viewModel.events.test {
      viewModel.delete(TagId("groceries-id"))
      deleted = (awaitItem() as Deleted).item
    }

    // the snackbar outlives the screen, so undo can be tapped after the view model is cleared
    viewModel.viewModelScope.cancel()
    viewModel.undoDelete(deleted)
    scope.advanceUntilIdle()

    assertThat(sync.changes.last().row to sync.changes.last().value)
      .isEqualTo("groceries-id" to MessageValue.Number(0))
  }

  @Test
  fun `Tags written to the database show up without a reload`() = runDatabaseTest { scope ->
    insertTag(id = "rent-id", tag = "rent")
    val viewModel = createViewModel(scope)

    viewModel.state.test {
      assertThat(awaitLoaded())
        .isInstanceOf(Success::class)
        .prop(Success::tags)
        .extracting(TagItem::tag)
        .containsExactly("rent")

      insertTag(id = "apple-id", tag = "apple")
      assertThat(awaitItem())
        .isInstanceOf(Success::class)
        .prop(Success::tags)
        .extracting(TagItem::tag)
        .containsExactly("apple", "rent")
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun `Hidden tags are left out by default`() = runDatabaseTest { scope ->
    insertTag(id = "groceries-id", tag = "groceries")
    insertTag(id = "rent-id", tag = "rent")
    hideTag("rent-id")

    val viewModel = createViewModel(scope)

    viewModel.state.test {
      assertThat(awaitLoaded())
        .isInstanceOf(Success::class)
        .prop(Success::tags)
        .extracting(TagItem::tag)
        .containsExactly("groceries")
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun `Hidden tags are listed when the show-hidden pref is on`() = runDatabaseTest { scope ->
    insertTag(id = "groceries-id", tag = "groceries")
    insertTag(id = "rent-id", tag = "rent")
    hideTag("rent-id")
    PreferencesDao(this, TestCoroutineContexts(scope.standardDispatcher))[ShowHiddenTags] = "true"

    val viewModel = createViewModel(scope)

    viewModel.state.test {
      var state = awaitLoaded()
      while ((state as? Success)?.tags?.size != 2) state = awaitItem()
      assertThat(state)
        .isInstanceOf(Success::class)
        .prop(Success::tags)
        .extracting(TagItem::tag, TagItem::hidden)
        .containsExactly("groceries" to false, "rent" to true)
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun `Hiding every tag yields the empty state`() = runDatabaseTest { scope ->
    insertTag(id = "rent-id", tag = "rent")
    hideTag("rent-id")

    val viewModel = createViewModel(scope)

    viewModel.state.test {
      assertThat(awaitLoaded()).isEqualTo(Empty)
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun `Hiding a tag syncs the change and emits an event`() = runDatabaseTest { scope ->
    insertTag(id = "rent-id", tag = "rent")
    val sync = TestBudgetSync()
    val viewModel = createViewModel(scope, sync)
    val item = viewModel.awaitTags().single()

    viewModel.events.test {
      viewModel.setHidden(item, hidden = true)
      assertThat(awaitItem()).isEqualTo(ListTagsEvent.Hidden(item))
    }

    assertThat(sync.changes)
      .extracting(LocalChange::row, LocalChange::column, LocalChange::value)
      .containsExactly(Triple("rent-id", "hidden", MessageValue.Number(1)))
  }

  @Test
  fun `Unhiding a tag syncs the change without an event`() = runDatabaseTest { scope ->
    insertTag(id = "rent-id", tag = "rent")
    val sync = TestBudgetSync()
    val viewModel = createViewModel(scope, sync)
    val item = viewModel.awaitTags().single()

    viewModel.events.test {
      viewModel.setHidden(item, hidden = false)
      scope.advanceUntilIdle()
      expectNoEvents()
    }

    assertThat(sync.changes)
      .extracting(LocalChange::row, LocalChange::column, LocalChange::value)
      .containsExactly(Triple("rent-id", "hidden", MessageValue.Number(0)))
  }

  @Test
  fun `A failed hide emits a VisibilityFailed event`() = runDatabaseTest { scope ->
    insertTag(id = "rent-id", tag = "rent")
    val viewModel = createViewModel(scope, sync = FailingSyncController())
    val item = viewModel.awaitTags().single()

    viewModel.events.test {
      viewModel.setHidden(item, hidden = true)
      assertThat(awaitItem()).isEqualTo(ListTagsEvent.VisibilityFailed("rent"))
    }
  }

  @Test
  fun `Toggling show-hidden syncs the pref`() = runDatabaseTest { scope ->
    val sync = TestBudgetSync()
    val viewModel = createViewModel(scope, sync)

    viewModel.setShowHidden(true)
    scope.advanceUntilIdle()

    assertThat(sync.changes)
      .extracting(LocalChange::row, LocalChange::column, LocalChange::value)
      .containsExactly(Triple("show-hidden-tags", "value", MessageValue.String("true")))
  }

  @Test
  fun `Query matches names and descriptions case-insensitively`() = runDatabaseTest { scope ->
    insertTag(id = "rent-id", tag = "rent", description = "Monthly FOOD and housing")
    insertTag(id = "groceries-id", tag = "groceries", description = "Weekly shop")
    insertTag(id = "food-id", tag = "Food")
    val viewModel = createViewModel(scope)

    viewModel.setQuery(" #food ")

    viewModel.state.test {
      assertThat(awaitQuery("food"))
        .prop(Success::tags)
        .extracting(TagItem::tag)
        .containsExactly("Food", "rent")
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun `Query with no matches gives an empty success`() = runDatabaseTest { scope ->
    insertTag(id = "groceries-id", tag = "groceries")
    val viewModel = createViewModel(scope)

    viewModel.setQuery("xyz")

    viewModel.state.test {
      assertThat(awaitQuery("xyz")).prop(Success::tags).isEmpty()
      cancelAndIgnoreRemainingEvents()
    }
  }

  private suspend fun ReceiveTurbine<ListTagsState>.awaitQuery(query: String): Success {
    var state = awaitItem()
    while (state !is Success || state.query != query) state = awaitItem()
    return state
  }

  private suspend fun ListTagsViewModel.awaitTags(): List<TagItem> {
    lateinit var tags: List<TagItem>
    state.test {
      tags = (awaitLoaded() as Success).tags
      cancelAndIgnoreRemainingEvents()
    }
    return tags
  }

  private suspend fun ReceiveTurbine<ListTagsState>.awaitLoaded(): ListTagsState {
    var state = awaitItem()
    while (state == Loading) state = awaitItem()
    return state
  }

  private fun BudgetDatabase.createViewModel(
    scope: TestScope,
    sync: BudgetSync = TestBudgetSync(),
    preferences: TagPreferences = TagPreferencesImpl(scope.buildPreferences()),
  ) =
    ListTagsViewModel(
      tagsDao = TagsDao(this, TestCoroutineContexts(scope.standardDispatcher)),
      transactionDao = TransactionDao(database = this),
      preferencesDao = PreferencesDao(this, TestCoroutineContexts(scope.standardDispatcher)),
      budgetSync = sync,
      preferences = preferences,
      budgetScope = BudgetCoroutineScope(scope),
      viewModelContext = scope.unconfinedViewModelContext,
    )

  private class FailingSyncController : BudgetSync {
    override suspend fun invoke(changes: List<LocalChange>): Unit = error("sync failed")

    override fun schedule() = Unit
  }
}

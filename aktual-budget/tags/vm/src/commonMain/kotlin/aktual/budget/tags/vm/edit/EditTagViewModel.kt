package aktual.budget.tags.vm.edit

import aktual.budget.db.dao.DatabaseTables.TAGS
import aktual.budget.db.dao.TagsDao
import aktual.budget.model.LocalChange
import aktual.budget.model.TagId
import aktual.budget.model.localChange
import aktual.budget.model.tombstone
import aktual.budget.tags.domain.sanitiseTagName
import aktual.budget.tags.domain.toColorOrNull
import aktual.budget.tags.domain.toHex
import aktual.budget.tags.vm.list.toTagItem
import aktual.budget.utils.BudgetSync
import aktual.core.utils.UuidGenerator
import aktual.core.utils.requireMessage
import aktual.core.utils.runCatchingCancellable
import aktual.di.BudgetScope
import aktual.di.ViewModelContext
import aktual.di.newScope
import aktual.log
import aktual.prefs.TagPreferences
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.cash.molecule.launchMolecule
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toPersistentMap
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Stable
@AssistedInject
class EditTagViewModel
internal constructor(
  @Assisted private val tagId: TagId?,
  private val tagsDao: TagsDao,
  private val uuidGenerator: UuidGenerator,
  private val budgetSync: BudgetSync,
  private val preferences: TagPreferences,
  viewModelContext: ViewModelContext,
) : ViewModel(viewModelContext.newScope()) {
  private val mutableLoaded = MutableStateFlow<Loaded?>(null)
  private val mutableFailure = MutableStateFlow<EditTagState.Failure?>(null)
  // other tag names, mapped to whether that tag is hidden
  private val mutableExistingNames = MutableStateFlow(persistentMapOf<String, Boolean>())
  private val mutableTag = MutableStateFlow("")
  private val mutableDescription = MutableStateFlow("")
  private val mutableColor = MutableStateFlow<Color?>(null)
  private val mutableColorError = MutableStateFlow(false)

  // The reason the last save failed, shown in an error dialog
  private val mutableSaveError = MutableStateFlow<String?>(null)
  val saveError: StateFlow<String?> = mutableSaveError.asStateFlow()

  private val mutableEvents =
    MutableSharedFlow<EditTagEvent>(
      replay = 0,
      extraBufferCapacity = 1,
      onBufferOverflow = DROP_OLDEST,
    )
  val events: SharedFlow<EditTagEvent> = mutableEvents.asSharedFlow()

  val state: StateFlow<EditTagState> =
    viewModelScope.launchMolecule(Immediate) {
      val loaded by mutableLoaded.collectAsState()
      val failure by mutableFailure.collectAsState()
      val color by mutableColor.collectAsState()
      failure?.let {
        return@launchMolecule it
      }
      when (val l = loaded) {
        null -> EditTagState.Loading
        else ->
          EditTagState.Editing(
            initialTag = l.tag,
            initialDescription = l.description,
            color = color,
            isNew = l.isNew,
          )
      }
    }

  val hasUnsavedChanges: StateFlow<Boolean> =
    viewModelScope.launchMolecule(Immediate) {
      val loaded by mutableLoaded.collectAsState()
      val tag by mutableTag.collectAsState()
      val description by mutableDescription.collectAsState()
      val color by mutableColor.collectAsState()
      val l = loaded
      l != null && (tag != l.tag || description != l.description || color != l.color)
    }

  val duplicateName: StateFlow<DuplicateName?> =
    viewModelScope.launchMolecule(Immediate) {
      val tag by mutableTag.collectAsState()
      val existingNames by mutableExistingNames.collectAsState()
      when (existingNames[sanitiseTagName(tag)]) {
        null -> null
        true -> Hidden
        false -> Visible
      }
    }

  val canSave: StateFlow<Boolean> =
    viewModelScope.launchMolecule(Immediate) {
      val tag by mutableTag.collectAsState()
      val colorError by mutableColorError.collectAsState()
      val existingNames by mutableExistingNames.collectAsState()
      val name = sanitiseTagName(tag)
      name.isNotEmpty() && !colorError && name !in existingNames
    }

  init {
    load()
  }

  private fun load() {
    viewModelScope.launch {
      mutableExistingNames.update { loadOtherTagNames() }

      if (tagId == null) {
        // seed a brand new tag with the colour last applied to a tag, so the user doesn't have to
        // re-pick the same colour every time
        val lastColor = preferences.lastUsedTagColor.get()?.toColorOrNull()
        reset(Loaded(isNew = true, color = lastColor))
        return@launch
      }

      val existing =
        runCatchingCancellable(
          attempt = { tagsDao.getTag(tagId)?.toTagItem() },
          onFailure = { e ->
            log.e(e) { "Failed loading tag $tagId" }
            mutableFailure.update { EditTagState.Failure(cause = e.requireMessage()) }
            return@launch
          },
        )

      if (existing == null) {
        // the tag was requested but doesn't exist - don't pretend it's a new one
        mutableFailure.update { EditTagState.Failure(cause = null) }
      } else {
        reset(
          Loaded(
            tag = existing.tag,
            description = existing.description,
            color = existing.color,
            isNew = false,
          ),
        )
      }
    }
  }

  // the active tag names other than the one being edited, so renaming a tag to itself stays allowed
  private suspend fun loadOtherTagNames(): PersistentMap<String, Boolean> =
    runCatchingCancellable(
      attempt = {
        tagsDao
          .getTags()
          .asSequence()
          .mapNotNull { it.toTagItem() }
          .filter { it.id != tagId }
          .associate { it.tag to it.hidden }
          .toPersistentMap()
      },
      onFailure = { e ->
        log.e(e) { "Failed loading existing tag names" }
        persistentMapOf()
      },
    )

  // seed the working edits from the loaded values, so there are initially no unsaved changes
  private fun reset(loaded: Loaded) {
    mutableTag.update { loaded.tag }
    mutableDescription.update { loaded.description }
    mutableColor.update { loaded.color }
    mutableLoaded.update { loaded }
  }

  fun setTag(tag: String) = mutableTag.update { tag }

  fun setDescription(description: String) = mutableDescription.update { description }

  fun setColor(color: Color?) = mutableColor.update { color }

  fun setColorError(isError: Boolean) = mutableColorError.update { isError }

  // Throws away unsaved edits. The screen resets its text fields too, since it owns the text
  fun revert() = mutableLoaded.value?.let(::reset)

  fun dismissSaveError() = mutableSaveError.update { null }

  fun save() {
    viewModelScope.launch {
      mutableSaveError.update { null }
      runCatchingCancellable(
        attempt = {
          val tag = sanitiseTagName(mutableTag.value)
          val description = mutableDescription.value.trim()
          val color = mutableColor.value?.toHex()

          // another row may already own this name - the tag column is UNIQUE. getTag returns null
          // for tombstoned rows, so a non-null owner that getTag can't see is a deleted tag still
          // squatting on the name. Only the rename path needs the extra lookup, so skip it on
          // create
          val owner = tagsDao.getTagIdByName(tag)
          val tombstonedOwner = tagId?.let { id ->
            owner?.takeIf { it != id && tagsDao.getTag(it) == null }
          }

          if (tagId != null && tombstonedOwner != null) {
            // renaming onto a deleted tag's name: writing the name onto our row would trip the
            // UNIQUE constraint, so retire the row we were editing and merge the edits onto the
            // deleted row, resurrecting it under its original id
            tagsDao.insert(
              id = tombstonedOwner,
              tag = tag,
              color = color,
              description = description,
            )
            budgetSync(
              listOf(tombstone(dataset = TAGS, row = tagId.toString())) +
                insertChanges(tombstonedOwner, tag, color, description),
            )
          } else {
            // creating a tag reuses any existing row with the same name - even a tombstoned one -
            // so the old id is resurrected rather than colliding with the UNIQUE constraint
            // (matches createTag)
            val id = tagId ?: owner ?: uuidGenerator(::TagId)
            tagsDao.insert(id = id, tag = tag, color = color, description = description)
            budgetSync(insertChanges(id, tag, color, description))
          }
          // remember the colour so the next new tag can default to it
          color?.let { preferences.lastUsedTagColor.set(it) }
          mutableEvents.tryEmit(FinishedSaving)
        },
        onFailure = { e ->
          log.e(e) { "Failed saving tag $tagId" }
          mutableSaveError.update { e.requireMessage() }
        },
      )
    }
  }

  private fun insertChanges(
    id: TagId,
    tag: String,
    color: String?,
    description: String?,
  ): List<LocalChange> {
    val row = id.toString()
    return listOf(
      localChange(TAGS, row, "id", row),
      localChange(TAGS, row, "tag", tag),
      localChange(TAGS, row, "color", color),
      localChange(TAGS, row, "description", description),
      localChange(TAGS, row, "tombstone", false),
    )
  }

  private data class Loaded(
    val tag: String = "",
    val description: String = "",
    val color: Color? = null,
    val isNew: Boolean = true,
  )

  @AssistedFactory
  @ManualViewModelAssistedFactoryKey
  @ContributesIntoMap(BudgetScope::class)
  interface Factory : ManualViewModelAssistedFactory {
    fun create(tagId: TagId?): EditTagViewModel
  }
}

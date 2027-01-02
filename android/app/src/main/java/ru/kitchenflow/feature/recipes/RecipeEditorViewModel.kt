package ru.kitchenflow.feature.recipes

import androidx.lifecycle.SavedStateHandle
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.kitchenflow.core.data.RecipeRepository
import ru.kitchenflow.core.data.photo.PhotoProcessor
import ru.kitchenflow.core.data.sync.SyncManager
import ru.kitchenflow.core.domain.DishGroup
import ru.kitchenflow.core.domain.Ingredient
import ru.kitchenflow.core.domain.NoteType
import ru.kitchenflow.core.domain.Recipe
import ru.kitchenflow.core.domain.RecipeNote
import ru.kitchenflow.core.domain.RecipeStep
import ru.kitchenflow.core.domain.Unit

data class IngredientDraft(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val qty: String = "",
    val unit: Unit = Unit.GRAM,
)

data class StepDraft(
    val id: String = UUID.randomUUID().toString(),
    val text: String = "",
)

data class NoteDraft(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "",
    val url: String = "",
    val type: NoteType = NoteType.LINK,
    val text: String = "",
)

data class RecipeEditorUiState(
    val isNew: Boolean = true,
    val loading: Boolean = false,
    val saving: Boolean = false,
    val title: String = "",
    val description: String = "",
    val servings: String = "2",
    val dishGroup: DishGroup = DishGroup.OTHER,
    val ingredients: List<IngredientDraft> = listOf(IngredientDraft()),
    val steps: List<StepDraft> = listOf(StepDraft()),
    val notes: List<NoteDraft> = emptyList(),
    val error: String? = null,
    val saved: Boolean = false,
    val migrationAwaiting: Boolean = false,
    val canEdit: Boolean = true,
    val photoVersion: Long = 0,
    val photoPreview: ByteArray? = null,
    val existingPhoto: ByteArray? = null,
    val photoDeleteRequested: Boolean = false,
    val photoProcessing: Boolean = false,
)

@HiltViewModel
class RecipeEditorViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: RecipeRepository,
    private val syncManager: SyncManager,
    private val photoProcessor: PhotoProcessor,
) : ViewModel() {
    init {
        syncManager.requestSync()
        syncManager.requestFlush()
    }

    private val recipeId: String = savedStateHandle["recipeId"] ?: NEW_RECIPE
    private val isNew = recipeId == NEW_RECIPE
    private var original: Recipe? = null
    // id нового рецепта стабилен между повторами сохранения: при ошибке фото рецепт не дублируется.
    private val newRecipeId: String = UUID.randomUUID().toString()

    private val _uiState = MutableStateFlow(RecipeEditorUiState(isNew = isNew, loading = !isNew))
    val uiState: StateFlow<RecipeEditorUiState> = _uiState.asStateFlow()

    init {
        if (!isNew) {
            viewModelScope.launch {
                val recipe = repository.observeRecipe(recipeId).first()
                if (recipe == null) {
                    _uiState.update { it.copy(loading = false, error = "Рецепт не найден") }
                } else {
                    original = recipe
                    _uiState.value = recipe.toEditorState()
                    if (recipe.photoVersion > 0) {
                        val bytes = repository.loadPhoto(recipe.id, recipe.photoVersion).getOrNull()
                        _uiState.update { current ->
                            if (current.photoVersion == recipe.photoVersion) {
                                current.copy(existingPhoto = bytes)
                            } else {
                                current
                            }
                        }
                    }
                }
            }
        }
    }

    private fun updateEditable(transform: (RecipeEditorUiState) -> RecipeEditorUiState) {
        _uiState.update { state ->
            if (state.canEdit && !state.migrationAwaiting) transform(state) else state
        }
    }

    fun setTitle(value: String) = updateEditable { it.copy(title = value, error = null) }

    fun pickPhoto(uri: Uri) {
        val state = _uiState.value
        if (!state.canEdit || state.migrationAwaiting) return
        viewModelScope.launch {
            _uiState.update { it.copy(photoProcessing = true, error = null) }
            photoProcessor.process(uri).fold(
                onSuccess = { bytes ->
                    _uiState.update {
                        it.copy(
                            photoPreview = bytes,
                            photoDeleteRequested = false,
                            photoProcessing = false,
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            photoProcessing = false,
                            error = error.message ?: "Не удалось обработать фото",
                        )
                    }
                },
            )
        }
    }

    fun removePhoto() = updateEditable { current ->
        when {
            current.photoPreview != null -> current.copy(photoPreview = null)
            current.photoVersion > 0 -> current.copy(
                photoDeleteRequested = true,
                existingPhoto = null,
            )
            else -> current
        }
    }

    fun setDescription(value: String) = updateEditable { it.copy(description = value) }

    fun setDishGroup(value: DishGroup) = updateEditable { it.copy(dishGroup = value) }

    fun addIngredient() = updateEditable {
        it.copy(ingredients = it.ingredients + IngredientDraft())
    }

    fun updateIngredient(id: String, transform: (IngredientDraft) -> IngredientDraft) =
        updateEditable { state ->
            state.copy(ingredients = state.ingredients.map { if (it.id == id) transform(it) else it })
        }

    fun removeIngredient(id: String) = updateEditable { state ->
        state.copy(ingredients = state.ingredients.filterNot { it.id == id })
    }

    fun addStep() = updateEditable { it.copy(steps = it.steps + StepDraft()) }

    fun updateStep(id: String, value: String) = updateEditable { state ->
        state.copy(steps = state.steps.map { if (it.id == id) it.copy(text = value) else it })
    }

    fun removeStep(id: String) = updateEditable { state ->
        state.copy(steps = state.steps.filterNot { it.id == id })
    }

    fun setNoteText(value: String) = updateEditable { state ->
        val existing = state.notes.firstOrNull { it.type == NoteType.TEXT }
        val notes = when {
            existing == null -> if (value.isBlank()) {
                state.notes
            } else {
                state.notes + NoteDraft(type = NoteType.TEXT, text = value)
            }
            else -> state.notes.map {
                if (it.id == existing.id) it.copy(text = value) else it
            }
        }
        state.copy(notes = notes)
    }

    fun updateNote(id: String, transform: (NoteDraft) -> NoteDraft) = updateEditable { state ->
        state.copy(notes = state.notes.map { if (it.id == id) transform(it) else it })
    }

    fun removeNote(id: String) = updateEditable { state ->
        state.copy(notes = state.notes.filterNot { it.id == id })
    }

    fun save() {
        val current = _uiState.value
        val title = current.title.trim()
        val servings = current.servings.toIntOrNull() ?: DEFAULT_SERVINGS
        if (current.migrationAwaiting) {
            _uiState.update {
                it.copy(error = "Ждёт переезда других участников — доступно только для чтения")
            }
            return
        }
        if (!current.canEdit) {
            _uiState.update { it.copy(error = "Только просмотр — недостаточно прав") }
            return
        }
        if (title.isBlank()) {
            _uiState.update { it.copy(error = "Введите название рецепта") }
            return
        }

        val recipe = Recipe(
            id = original?.id ?: newRecipeId,
            ownerUid = original?.ownerUid.orEmpty(),
            memberUids = original?.memberUids.orEmpty(),
            title = title,
            description = current.description.trim(),
            servings = servings,
            prepMinutes = original?.prepMinutes,
            cookMinutes = original?.cookMinutes,
            dishGroup = current.dishGroup,
            ingredients = current.ingredients
                .filter { it.name.isNotBlank() }
                .map { draft ->
                    Ingredient(
                        id = draft.id,
                        name = draft.name.trim(),
                        qty = draft.qty.replace(',', '.').toDoubleOrNull(),
                        unit = draft.unit,
                    )
                },
            steps = current.steps
                .filter { it.text.isNotBlank() }
                .mapIndexed { index, draft ->
                    RecipeStep(id = draft.id, order = index + 1, text = draft.text.trim())
                },
            notes = current.notes
                .filter {
                    it.title.isNotBlank() || it.text.isNotBlank() || it.url.isNotBlank()
                }
                .mapIndexed { index, draft ->
                    val text = draft.text.trim()
                    RecipeNote(
                        id = draft.id,
                        type = draft.type,
                        title = draft.title.trim().ifBlank { text },
                        url = draft.url.trim().takeIf { it.isNotBlank() },
                        text = text.takeIf { it.isNotBlank() },
                        order = index,
                    )
                },
            tags = original?.tags.orEmpty(),
            createdAt = original?.createdAt ?: Instant.now(),
            updatedAt = Instant.now(),
            photoVersion = original?.photoVersion ?: 0,
            role = original?.role ?: ru.kitchenflow.core.domain.ShareRole.OWNER,
            migrationAwaiting = original?.migrationAwaiting ?: false,
        )

        viewModelScope.launch {
            _uiState.update { it.copy(saving = true, error = null) }
            val saved = repository.saveRecipe(recipe)
            if (saved.isFailure) {
                _uiState.update {
                    it.copy(
                        saving = false,
                        error = saved.exceptionOrNull()?.message ?: "Не удалось сохранить",
                    )
                }
                return@launch
            }
            // Рецепт уже существует на сервере/локально: повтор сохранения не создаёт вторую сущность.
            original = recipe
            val currentState = _uiState.value
            val preview = currentState.photoPreview
            val photoResult: Result<*>? = when {
                preview != null -> repository.uploadPhoto(recipe.id, preview)
                currentState.photoDeleteRequested -> repository.deletePhoto(recipe.id)
                else -> null
            }
            if (photoResult?.isFailure == true) {
                _uiState.update {
                    it.copy(
                        saving = false,
                        isNew = false,
                        error = "Рецепт сохранён, но фото не обновилось: " +
                            (photoResult.exceptionOrNull()?.message ?: "ошибка"),
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        saving = false,
                        saved = true,
                        error = null,
                        existingPhoto = preview ?: if (currentState.photoDeleteRequested) null else it.existingPhoto,
                        photoDeleteRequested = false,
                    )
                }
            }
        }
    }

    private fun Recipe.toEditorState() = RecipeEditorUiState(
        isNew = false,
        loading = false,
        title = title,
        description = description,
        servings = servings.toString(),
        dishGroup = dishGroup,
        ingredients = ingredients.map {
            IngredientDraft(
                id = it.id,
                name = it.name,
                qty = it.qty?.toString()?.replace('.', ',').orEmpty(),
                unit = it.unit,
            )
        }.ifEmpty { listOf(IngredientDraft()) },
        steps = steps.sortedBy { it.order }.map { StepDraft(id = it.id, text = it.text) }
            .ifEmpty { listOf(StepDraft()) },
        notes = notes.sortedBy { it.order }.map {
            NoteDraft(
                id = it.id,
                title = it.title,
                url = it.url.orEmpty(),
                type = it.type,
                text = it.text.orEmpty(),
            )
        },
        migrationAwaiting = migrationAwaiting,
        canEdit = canEdit,
        photoVersion = photoVersion,
    )

    companion object {
        const val NEW_RECIPE = "new"
        private const val DEFAULT_SERVINGS = 2
    }
}

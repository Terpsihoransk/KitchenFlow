package ru.kitchenflow.feature.recipes

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.kitchenflow.R
import ru.kitchenflow.core.designsystem.KfAwaitingBanner
import ru.kitchenflow.core.designsystem.KfPrimaryButton
import ru.kitchenflow.core.designsystem.LocalKfPalette
import ru.kitchenflow.core.domain.DishGroup
import ru.kitchenflow.core.domain.NoteType
import ru.kitchenflow.core.domain.Unit as IngredientUnit

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecipeEditorScreen(
    onBack: () -> Unit,
    onSaved: () -> Unit,
    viewModel: RecipeEditorViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = LocalKfPalette.current
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.pickPhoto(uri)
    }

    LaunchedEffect(state.saved) {
        if (state.saved) onSaved()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                onClick = onBack,
                color = palette.surface,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier.size(40.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(R.drawable.ic_arrow_back),
                        contentDescription = "Назад",
                        tint = palette.ink,
                        modifier = Modifier.size(19.dp),
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = if (state.isNew) "Новый рецепт" else "Редактировать рецепт",
                style = MaterialTheme.typography.titleLarge,
                color = palette.ink,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = viewModel::save, enabled = !state.saving && !state.loading && state.canEdit && !state.migrationAwaiting) {
                if (state.saving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = palette.accent,
                    )
                } else {
                    Text(
                        text = "Сохранить",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.accent,
                    )
                }
            }
        }

        if (state.loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = palette.accent)
            }
            return@Column
        }

        if (state.migrationAwaiting) {
            KfAwaitingBanner(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
            )
        } else if (!state.canEdit) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                color = palette.surface,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, palette.border),
            ) {
                Text(
                    text = "Только просмотр — недостаточно прав",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.muted,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                )
            }
        }
        val editable = state.canEdit && !state.migrationAwaiting
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 4.dp,
                bottom = 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                OutlinedTextField(
                    value = state.title,
                    onValueChange = viewModel::setTitle,
                    enabled = editable,
                    label = { Text("Название") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = kfFieldColors(),
                    shape = RoundedCornerShape(12.dp),
                )
            }
            item {
                OutlinedTextField(
                    value = state.description,
                    onValueChange = viewModel::setDescription,
                    enabled = editable,
                    label = { Text("Короткое описание") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                    colors = kfFieldColors(),
                    shape = RoundedCornerShape(12.dp),
                )
            }
            item {
                PhotoEditorSection(
                    state = state,
                    onPick = {
                        pickPhoto.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
                    },
                    onRemove = viewModel::removePhoto,
                )
            }
            item {
                Column(Modifier.fillMaxWidth()) {
                    Text(
                        text = "Группа блюда",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.muted,
                    )
                    Spacer(Modifier.height(5.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        DishGroup.entries.forEach { group ->
                            GroupPill(
                                group = group,
                                selected = state.dishGroup == group,
                                enabled = editable,
                                onClick = { viewModel.setDishGroup(group) },
                            )
                        }
                    }
                }
            }

            item {
                SectionTitle("Ингредиенты") {
                    if (editable) {
                        TextButton(onClick = viewModel::addIngredient) {
                            Text("+ Добавить", color = palette.accent)
                        }
                    }
                }
            }
            items(state.ingredients.size, key = { state.ingredients[it].id }) { index ->
                val ingredient = state.ingredients[index]
                IngredientEditorRow(
                    draft = ingredient,
                    enabled = editable,
                    onName = { value ->
                        viewModel.updateIngredient(ingredient.id) { it.copy(name = value) }
                    },
                    onQty = { value ->
                        viewModel.updateIngredient(ingredient.id) { it.copy(qty = value) }
                    },
                    onUnit = { unit ->
                        viewModel.updateIngredient(ingredient.id) { it.copy(unit = unit) }
                    },
                    onRemove = { viewModel.removeIngredient(ingredient.id) },
                )
            }

            item {
                SectionTitle("Шаги")
            }
            items(state.steps.size, key = { state.steps[it].id }) { index ->
                val step = state.steps[index]
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = (index + 1).toString(),
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.accent,
                        modifier = Modifier.width(24.dp),
                    )
                    OutlinedTextField(
                        value = step.text,
                        onValueChange = { viewModel.updateStep(step.id, it) },
                        enabled = editable,
                        placeholder = { Text("Что сделать") },
                        modifier = Modifier.weight(1f),
                        colors = kfFieldColors(),
                        shape = RoundedCornerShape(12.dp),
                    )
                    IconButton(onClick = { viewModel.removeStep(step.id) }, enabled = editable) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Удалить шаг",
                            tint = palette.muted2,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
            if (editable) {
                item {
                    TextButton(onClick = viewModel::addStep) {
                        Text("+ Добавить шаг", color = palette.accent)
                    }
                }
            }

            item {
                SectionTitle("Заметки")
            }
            item {
                OutlinedTextField(
                    value = state.notes.firstOrNull { it.type == NoteType.TEXT }?.text.orEmpty(),
                    onValueChange = viewModel::setNoteText,
                    enabled = editable,
                    label = { Text("Заметка") },
                    minLines = 3,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                    colors = kfFieldColors(),
                    shape = RoundedCornerShape(12.dp),
                )
            }
            val linkNotes = state.notes.filter { it.type != NoteType.TEXT }
            items(linkNotes.size, key = { linkNotes[it].id }) { index ->
                val note = linkNotes[index]
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = note.title,
                            onValueChange = { value ->
                                viewModel.updateNote(note.id) { it.copy(title = value) }
                            },
                            enabled = editable,
                            label = { Text("Название заметки") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            colors = kfFieldColors(),
                            shape = RoundedCornerShape(12.dp),
                        )
                        IconButton(onClick = { viewModel.removeNote(note.id) }, enabled = editable) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Удалить заметку",
                                tint = palette.muted2,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    OutlinedTextField(
                        value = note.url,
                        onValueChange = { value ->
                            viewModel.updateNote(note.id) { it.copy(url = value) }
                        },
                        enabled = editable,
                        label = { Text("Ссылка") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = kfFieldColors(),
                        shape = RoundedCornerShape(12.dp),
                    )
                }
            }

            if (state.error != null) {
                item {
                    Text(
                        text = state.error.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.danger,
                    )
                }
            }

            item {
                KfPrimaryButton(
                    text = "Сохранить рецепт",
                    onClick = viewModel::save,
                    loading = state.saving,
                    enabled = state.canEdit && !state.migrationAwaiting,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun GroupPill(
    group: DishGroup,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalKfPalette.current
    Surface(
        onClick = { if (enabled) onClick() },
        color = if (selected) palette.accent else palette.surface,
        contentColor = if (selected) Color.White else palette.muted,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, if (selected) palette.accent else palette.border),
    ) {
        Text(
            text = group.title,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun IngredientEditorRow(
    draft: IngredientDraft,
    enabled: Boolean,
    onName: (String) -> Unit,
    onQty: (String) -> Unit,
    onUnit: (IngredientUnit) -> Unit,
    onRemove: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        OutlinedTextField(
            value = draft.name,
            onValueChange = onName,
            enabled = enabled,
            placeholder = { Text("Продукт") },
            singleLine = true,
            modifier = Modifier.weight(1f),
            colors = kfFieldColors(),
            shape = RoundedCornerShape(10.dp),
        )
        OutlinedTextField(
            value = draft.qty,
            onValueChange = onQty,
            enabled = enabled,
            placeholder = { Text("Кол-во") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.width(96.dp),
            colors = kfFieldColors(),
            shape = RoundedCornerShape(10.dp),
        )
        UnitPicker(unit = draft.unit, enabled = enabled, onUnit = onUnit)
        IconButton(onClick = onRemove, enabled = enabled) {
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = "Удалить ингредиент",
                tint = LocalKfPalette.current.muted2,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun UnitPicker(unit: IngredientUnit, enabled: Boolean, onUnit: (IngredientUnit) -> Unit) {
    val palette = LocalKfPalette.current
    var expanded by remember { mutableStateOf(false) }
    Box {
        Surface(
            onClick = { if (enabled) expanded = true },
            color = palette.surface,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, palette.border),
        ) {
            Text(
                text = unit.label,
                style = MaterialTheme.typography.labelMedium,
                color = palette.ink,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 8.dp),
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            IngredientUnit.entries.forEach { item ->
                DropdownMenuItem(
                    text = { Text(item.label) },
                    onClick = {
                        onUnit(item)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
private fun SectionTitle(title: String, action: (@Composable () -> Unit)? = null) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = LocalKfPalette.current.muted,
            modifier = Modifier.weight(1f),
        )
        action?.invoke()
    }
}

@Composable
private fun kfFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = LocalKfPalette.current.accent,
    unfocusedBorderColor = LocalKfPalette.current.border,
    focusedLabelColor = LocalKfPalette.current.accent,
    unfocusedLabelColor = LocalKfPalette.current.muted,
    cursorColor = LocalKfPalette.current.accent,
    focusedContainerColor = LocalKfPalette.current.surface,
    unfocusedContainerColor = LocalKfPalette.current.surface,
)


@Composable
private fun PhotoEditorSection(
    state: RecipeEditorUiState,
    onPick: () -> Unit,
    onRemove: () -> Unit,
) {
    val palette = LocalKfPalette.current
    val bytes = state.photoPreview ?: state.existingPhoto
    val bitmap = remember(bytes) {
        bytes?.let { data ->
            runCatching { BitmapFactory.decodeByteArray(data, 0, data.size)?.asImageBitmap() }.getOrNull()
        }
    }
    Column(Modifier.fillMaxWidth()) {
        Text(
            text = "Фото рецепта",
            style = MaterialTheme.typography.labelSmall,
            color = palette.muted,
        )
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(palette.accentSoft),
            contentAlignment = Alignment.Center,
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = "Миниатюра рецепта",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    painter = painterResource(R.drawable.ic_basket),
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(36.dp),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = when {
                state.photoProcessing -> "Обрабатываем фото…"
                state.photoDeleteRequested -> "Фото будет удалено после сохранения"
                bytes != null -> "Миниатюра JPEG, до 1080 px по длинной стороне"
                else -> "Одна миниатюра: JPEG до 1080 px, без обрезки"
            },
            style = MaterialTheme.typography.bodySmall,
            color = if (state.photoDeleteRequested) palette.danger else palette.muted,
        )
        if (state.canEdit && !state.migrationAwaiting) {
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                KfPrimaryButton(
                    text = if (bytes != null) "Заменить фото" else "Выбрать фото",
                    onClick = onPick,
                    enabled = !state.photoProcessing,
                    modifier = Modifier.weight(1f),
                )
                if (bytes != null || state.photoVersion > 0) {
                    TextButton(
                        onClick = onRemove,
                        enabled = !state.photoProcessing && !state.photoDeleteRequested,
                    ) {
                        Text("Удалить", color = palette.danger)
                    }
                }
            }
        }
    }
}

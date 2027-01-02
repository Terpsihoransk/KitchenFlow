package ru.kitchenflow.feature.recipes

import android.graphics.BitmapFactory
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Notes
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.collect
import ru.kitchenflow.R
import ru.kitchenflow.core.designsystem.KfAwaitingBanner
import ru.kitchenflow.core.designsystem.KfPrimaryButton
import ru.kitchenflow.core.designsystem.KfSecondaryButton
import ru.kitchenflow.core.designsystem.KfTag
import ru.kitchenflow.core.designsystem.LocalKfPalette
import ru.kitchenflow.core.domain.Ingredient
import ru.kitchenflow.core.domain.MealSlot
import ru.kitchenflow.core.domain.NoteType
import ru.kitchenflow.core.domain.PlanDay
import ru.kitchenflow.core.domain.QuantityFormatter
import ru.kitchenflow.core.domain.Recipe
import ru.kitchenflow.core.domain.RecipeNote
import ru.kitchenflow.core.domain.RecipeStep

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecipeDetailScreen(
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
    onShare: (String) -> Unit,
    onSoon: (String) -> Unit,
    viewModel: RecipeDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val plan by viewModel.plan.collectAsStateWithLifecycle()
    val palette = LocalKfPalette.current
    var showPlanDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { message -> onSoon(message) }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundIconButton(
                icon = R.drawable.ic_arrow_back,
                contentDescription = "Назад",
                onClick = onBack,
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = "РЕЦЕПТ",
                style = MaterialTheme.typography.labelSmall,
                color = palette.muted,
            )
            Spacer(Modifier.weight(1f))
            state.recipe?.takeIf { it.canEdit }?.let { recipe ->
                Surface(
                    onClick = { onEdit(recipe.id) },
                    color = palette.surface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = "Редактировать",
                            tint = palette.ink,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                Spacer(Modifier.width(6.dp))
            }
            RoundIconButton(
                icon = R.drawable.ic_share,
                contentDescription = "Поделиться",
                onClick = { state.recipe?.let { recipe -> onShare(recipe.id) } },
            )
        }

        when {
            state.loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = palette.accent)
                }
            }

            state.recipe == null -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = state.error ?: "Рецепт не найден",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.muted,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            else -> {
                val recipe = checkNotNull(state.recipe)
                if (recipe.migrationAwaiting) {
                    KfAwaitingBanner(modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
                }
                var photoBytes by remember(recipe.id, recipe.photoVersion) {
                    mutableStateOf<ByteArray?>(null)
                }
                LaunchedEffect(recipe.id, recipe.photoVersion) {
                    photoBytes = if (recipe.photoVersion > 0) {
                        viewModel.loadPhoto(recipe.id, recipe.photoVersion).getOrNull()
                    } else {
                        null
                    }
                }
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item { RecipeHero(recipe, photoBytes) }
                    item { MetaChips(recipe) }
                    item {
                        Text(
                            text = recipe.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.muted,
                        )
                    }
                    if (recipe.notes.isNotEmpty()) {
                        item { NotesCard(recipe.notes) }
                    }
                    item { SectionHeader("Ингредиенты", recipe.ingredients.size) }
                    item {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            recipe.ingredients.forEach { IngredientChip(it) }
                        }
                    }
                    item { SectionHeader("Приготовление", recipe.steps.size) }
                    items(recipe.steps.sortedBy { it.order }, key = { it.id }) { step ->
                        StepRow(step)
                    }
                    if (recipe.tags.isNotEmpty()) {
                        item {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                recipe.tags.forEach { tag ->
                                    KfTag(
                                        text = tag,
                                        background = palette.tagSage,
                                        color = palette.tagSageInk,
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    KfPrimaryButton(
                        text = "В список",
                        onClick = viewModel::addToList,
                        icon = R.drawable.ic_basket,
                        modifier = Modifier.weight(1f),
                    )
                    KfSecondaryButton(
                        text = "В план",
                        onClick = { showPlanDialog = true },
                        icon = R.drawable.ic_calendar,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }

    if (showPlanDialog) {
        val days = plan?.days().orEmpty()
        AddToPlanDialog(
            days = days,
            initialDate = days.firstOrNull { it.isToday }?.date ?: days.firstOrNull()?.date.orEmpty(),
            initialServings = state.recipe?.servings ?: 1,
            onDismiss = { showPlanDialog = false },
            onConfirm = { date, slot, servings ->
                viewModel.addToPlan(date, slot, servings)
                showPlanDialog = false
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddToPlanDialog(
    days: List<PlanDay>,
    initialDate: String,
    initialServings: Int,
    onDismiss: () -> Unit,
    onConfirm: (String, MealSlot, Int) -> Unit,
) {
    val palette = LocalKfPalette.current
    var date by remember { mutableStateOf(initialDate) }
    var slot by remember { mutableStateOf(MealSlot.DINNER) }
    var servings by remember { mutableStateOf(initialServings.toString()) }

    LaunchedEffect(days, initialDate) {
        if (date.isBlank()) {
            date = initialDate.ifBlank { days.firstOrNull()?.date.orEmpty() }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("В план") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (days.isEmpty()) {
                    Text(
                        text = "План ещё не загружен",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.muted,
                    )
                } else {
                    Text(
                        text = "День",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.muted,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        days.forEach { day ->
                            PlanPickerChip(
                                text = "${day.label} ${day.dayOfMonth}",
                                selected = day.date == date,
                                onClick = { date = day.date },
                            )
                        }
                    }
                    Text(
                        text = "Приём пищи",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.muted,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        MealSlot.entries.forEach { item ->
                            PlanPickerChip(
                                text = item.title,
                                selected = item == slot,
                                onClick = { slot = item },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = servings,
                        onValueChange = { value ->
                            if (value.length <= 3 && value.all { it.isDigit() }) servings = value
                        },
                        label = { Text("Порции") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(10.dp),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm(date, slot, servings.toIntOrNull() ?: initialServings)
                },
                enabled = days.isNotEmpty() && date.isNotBlank(),
            ) {
                Text("Добавить", color = palette.accent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена", color = palette.muted)
            }
        },
    )
}

@Composable
private fun PlanPickerChip(text: String, selected: Boolean, onClick: () -> Unit) {
    val palette = LocalKfPalette.current
    Surface(
        onClick = onClick,
        color = if (selected) palette.accent else palette.surface,
        contentColor = if (selected) Color.White else palette.ink,
        shape = RoundedCornerShape(9.dp),
        border = BorderStroke(1.dp, if (selected) palette.accent else palette.border),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun RecipeHero(recipe: Recipe, photoBytes: ByteArray?) {
    val palette = LocalKfPalette.current
    val photo = remember(photoBytes) {
        photoBytes?.let { data ->
            runCatching { BitmapFactory.decodeByteArray(data, 0, data.size)?.asImageBitmap() }.getOrNull()
        }
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(170.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(palette.accent),
    ) {
        if (photo != null) {
            Image(
                bitmap = photo,
                contentDescription = "Миниатюра рецепта",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.22f)),
            )
        } else {
            Icon(
                painter = painterResource(recipe.dishGroup.iconRes()),
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.16f),
                modifier = Modifier
                    .size(132.dp)
                    .align(Alignment.Center),
            )
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(14.dp),
        ) {
            Surface(
                color = Color.White.copy(alpha = 0.9f),
                shape = RoundedCornerShape(6.dp),
            ) {
                Text(
                    text = recipe.dishGroup.title,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.accent,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = recipe.title,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MetaChips(recipe: Recipe) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        recipe.totalMinutes?.let { MetaChip(R.drawable.ic_calendar, "$it мин") }
        MetaChip(R.drawable.ic_basket, "${recipe.ingredients.size} ингредиентов")
        MetaChip(R.drawable.ic_book, "${recipe.steps.size} шагов")
    }
}

@Composable
private fun MetaChip(@DrawableRes icon: Int, text: String) {
    val palette = LocalKfPalette.current
    Surface(
        color = palette.surface,
        shape = RoundedCornerShape(9.dp),
        border = BorderStroke(1.dp, palette.border),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(13.dp),
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = palette.ink,
            )
        }
    }
}

// Only http(s) links are openable: a URL without a scheme or with another scheme can crash LocalUriHandler.
internal fun RecipeNote.openableUrl(): String? {
    val candidate = url?.trim().orEmpty()
    return candidate.takeIf {
        OPENABLE_URL_PREFIXES.any { prefix -> candidate.startsWith(prefix, ignoreCase = true) }
    }
}

private val OPENABLE_URL_PREFIXES = listOf("http://", "https://")

@Composable
private fun NotesCard(notes: List<RecipeNote>) {
    val palette = LocalKfPalette.current
    val uriHandler = LocalUriHandler.current
    Surface(
        color = palette.tagPeach,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, palette.tagPeachInk.copy(alpha = 0.18f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(10.dp)) {
            Text(
                text = "ЗАМЕТКА",
                style = MaterialTheme.typography.labelSmall,
                color = palette.tagPeachInk,
            )
            Spacer(Modifier.height(4.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                notes.forEach { note ->
                    val url = note.openableUrl()
                    val actionIconDescription = when {
                        url == null -> null
                        note.type == NoteType.VIDEO -> "Открыть видео"
                        else -> "Открыть ссылку"
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .then(
                                if (url != null) {
                                    Modifier.clickable(role = Role.Button) {
                                        runCatching { uriHandler.openUri(url) }
                                    }
                                } else {
                                    Modifier
                                },
                            )
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = when {
                                note.type == NoteType.VIDEO -> Icons.Outlined.PlayCircle
                                url != null -> Icons.Outlined.Link
                                else -> Icons.Outlined.Notes
                            },
                            contentDescription = actionIconDescription,
                            tint = palette.tagPeachInk,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(Modifier.width(7.dp))
                        Text(
                            text = note.title,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.ink,
                            textDecoration = if (url != null) TextDecoration.Underline else null,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String, count: Int) {
    val palette = LocalKfPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = palette.muted,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.labelSmall,
            color = palette.muted2,
        )
    }
}

@Composable
private fun IngredientChip(ingredient: Ingredient) {
    val palette = LocalKfPalette.current
    Surface(
        color = palette.surface,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, palette.border),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = ingredient.name,
                style = MaterialTheme.typography.bodySmall,
                color = palette.ink,
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = QuantityFormatter.format(ingredient.qty, ingredient.qtyMax, ingredient.unit),
                style = MaterialTheme.typography.labelSmall,
                color = palette.muted,
            )
        }
    }
}

@Composable
private fun StepRow(step: RecipeStep) {
    val palette = LocalKfPalette.current
    Row(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(palette.accentSoft),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = step.order.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = palette.accent,
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = step.text,
            style = MaterialTheme.typography.bodySmall,
            color = palette.ink,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

@Composable
private fun RoundIconButton(
    @DrawableRes icon: Int,
    contentDescription: String,
    onClick: () -> Unit,
) {
    val palette = LocalKfPalette.current
    Surface(
        onClick = onClick,
        color = palette.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, palette.border),
        modifier = Modifier.size(40.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                painter = painterResource(icon),
                contentDescription = contentDescription,
                tint = palette.ink,
                modifier = Modifier.size(19.dp),
            )
        }
    }
}

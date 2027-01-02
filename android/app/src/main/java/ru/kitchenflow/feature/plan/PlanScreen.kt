package ru.kitchenflow.feature.plan

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import ru.kitchenflow.R
import ru.kitchenflow.core.designsystem.KfAwaitingBanner
import ru.kitchenflow.core.designsystem.KfEmptyState
import ru.kitchenflow.core.designsystem.KfIconTile
import ru.kitchenflow.core.designsystem.KfPrimaryButton
import ru.kitchenflow.core.designsystem.KfSecondaryButton
import ru.kitchenflow.core.designsystem.KfTag
import ru.kitchenflow.core.designsystem.KfTextButton
import ru.kitchenflow.core.designsystem.LocalKfPalette
import ru.kitchenflow.core.domain.AggregatedItem
import ru.kitchenflow.core.domain.MealSlot
import ru.kitchenflow.core.domain.PlanDay
import ru.kitchenflow.core.domain.PlanEntry
import ru.kitchenflow.core.domain.PlanWeek
import ru.kitchenflow.core.domain.QuantityFormatter
import ru.kitchenflow.core.domain.Recipe
import ru.kitchenflow.core.domain.ShoppingItem
import ru.kitchenflow.core.domain.ShoppingListPreview
import ru.kitchenflow.feature.recipes.iconRes

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlanScreen(
    onSoon: (String) -> Unit,
    onOpenRecipe: (String) -> Unit,
    onOpenList: () -> Unit,
    onShare: (String?) -> Unit,
    viewModel: PlanViewModel = hiltViewModel(),
) {
    val palette = LocalKfPalette.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val plan = state.plan
    val days = state.days
    var pickerSlot by remember { mutableStateOf<MealSlot?>(null) }
    var selectedEntry by remember { mutableStateOf<PlanEntry?>(null) }
    var datePickerOpen by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is PlanEvent.Message -> onSoon(event.text)
                PlanEvent.OpenList -> onOpenList()
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "План",
                style = MaterialTheme.typography.headlineLarge,
                color = palette.ink,
                modifier = Modifier.weight(1f),
            )
            Surface(
                onClick = { onShare(state.plan?.id) },
                color = palette.surface,
                shape = RoundedCornerShape(11.dp),
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier.size(40.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(R.drawable.ic_share),
                        contentDescription = "Поделиться",
                        tint = palette.ink,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Spacer(Modifier.width(6.dp))
            KfIconTile(
                icon = R.drawable.ic_calendar,
                size = 40,
                modifier = Modifier
                    .clip(RoundedCornerShape(11.dp))
                    .clickable { datePickerOpen = true }
                    .semantics { contentDescription = "Выбрать неделю" },
            )
        }
        if (state.migrationAwaiting) {
            KfAwaitingBanner(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = viewModel::previousWeek) {
                Icon(
                    imageVector = Icons.Outlined.ChevronLeft,
                    contentDescription = "Предыдущая неделя",
                    tint = palette.muted,
                )
            }
            Text(
                text = state.weekPeriod.ifBlank { "Неделя" },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = palette.ink,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = viewModel::nextWeek) {
                Icon(
                    imageVector = Icons.Outlined.ChevronRight,
                    contentDescription = "Следующая неделя",
                    tint = palette.muted,
                )
            }
        }
        if (!state.loading && !state.isCurrentWeek) {
            KfTextButton(
                text = "Текущая неделя",
                onClick = viewModel::goToCurrentWeek,
                modifier = Modifier.align(Alignment.CenterHorizontally),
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

            plan == null || days.isEmpty() -> {
                KfEmptyState(
                    icon = R.drawable.ic_calendar,
                    title = "План пуст",
                    message = "Добавьте рецепты в план, чтобы собрать список покупок",
                    primaryText = "Обновить",
                    onPrimary = { onSoon("План ещё не загружен") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                )
            }

            else -> {
                WeekStrip(
                    days = days,
                    selectedDate = state.selectedDate,
                    onSelect = viewModel::selectDate,
                )
                SummaryCard(
                    mealCount = state.weekMealCount,
                    recipeCount = state.weekRecipeCount,
                )
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(MealSlot.entries, key = { it.name }) { slot ->
                        val entry = state.entries.firstOrNull { it.slot == slot }
                        Column {
                            Text(
                                text = slot.title.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.muted,
                                modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
                            )
                            if (entry == null) {
                                EmptySlotCard(
                                    slot = slot,
                                    onAdd = { pickerSlot = slot },
                                )
                            } else {
                                FilledSlotCard(
                                    entry = entry,
                                    onClick = { selectedEntry = entry },
                                )
                            }
                        }
                    }
                }
                KfPrimaryButton(
                    text = if (state.previewLoading) "Считаю список" else "Собрать список",
                    onClick = viewModel::buildPreview,
                    icon = R.drawable.ic_basket,
                    loading = state.previewLoading || state.applying,
                    enabled = state.weekEntries.isNotEmpty(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                )
            }
        }
    }

    if (datePickerOpen) {
        WeekPickerDialog(
            weekStart = state.weekStart,
            onSelect = { date ->
                viewModel.selectWeek(date)
                datePickerOpen = false
            },
            onDismiss = { datePickerOpen = false },
        )
    }

    pickerSlot?.let { slot ->
        RecipePickerSheet(
            slot = slot,
            date = state.selectedDate,
            recipes = state.recipes,
            onDismiss = { pickerSlot = null },
            onPick = { recipe ->
                viewModel.addRecipe(state.selectedDate, slot, recipe, recipe.servings)
                pickerSlot = null
            },
        )
    }

    selectedEntry?.let { entry ->
        EntryDialog(
            entry = entry,
            onOpen = {
                selectedEntry = null
                onOpenRecipe(entry.recipeId)
            },
            onReplace = {
                selectedEntry = null
                pickerSlot = entry.slot
            },
            onRemove = {
                viewModel.removeEntry(entry.id)
                selectedEntry = null
            },
            onDismiss = { selectedEntry = null },
        )
    }

    state.preview?.let { preview ->
        CollectPreviewSheet(
            preview = preview,
            includeBase = state.includeBase,
            keepChecked = state.keepChecked,
            applying = state.applying,
            onIncludeBaseChange = viewModel::setIncludeBase,
            onKeepCheckedChange = viewModel::setKeepChecked,
            onApply = viewModel::applyPreview,
            onDismiss = viewModel::dismissPreview,
        )
    }
}

@Composable
private fun WeekStrip(
    days: List<PlanDay>,
    selectedDate: String,
    onSelect: (String) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        days.forEach { day ->
            DayChip(
                day = day,
                selected = day.date == selectedDate,
                onClick = { onSelect(day.date) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun DayChip(
    day: PlanDay,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalKfPalette.current
    Surface(
        onClick = onClick,
        color = if (selected) palette.accent else palette.surface,
        contentColor = if (selected) Color.White else palette.ink,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, if (selected) palette.accent else palette.border),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = day.label,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) Color.White.copy(alpha = 0.8f) else palette.muted,
                maxLines = 1,
            )
            Text(
                text = day.dayOfMonth.toString(),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
            Box(
                modifier = Modifier
                    .size(4.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            day.isToday && selected -> Color.White
                            day.isToday -> palette.accent
                            else -> Color.Transparent
                        },
                    ),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WeekPickerDialog(
    weekStart: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalKfPalette.current
    val initialMillis = remember(weekStart) {
        (PlanWeek.startOf(weekStart) ?: PlanWeek.startOf(LocalDate.now()))
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()
    }
    val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val millis = pickerState.selectedDateMillis
                    if (millis == null) {
                        onDismiss()
                    } else {
                        val date = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        onSelect(date.toString())
                    }
                },
            ) {
                Text("Перейти", color = palette.accent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена", color = palette.muted)
            }
        },
    ) {
        DatePicker(
            state = pickerState,
            title = {
                Text(
                    text = "Выберите дату",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.ink,
                    modifier = Modifier.padding(start = 24.dp, top = 16.dp),
                )
            },
            showModeToggle = false,
            colors = DatePickerDefaults.colors(
                containerColor = palette.background,
                selectedDayContainerColor = palette.accent,
                selectedDayContentColor = Color.White,
                todayDateBorderColor = palette.accent,
            ),
        )
    }
}

@Composable
private fun SummaryCard(mealCount: Int, recipeCount: Int) {
    val palette = LocalKfPalette.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        color = palette.accentSoft,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, palette.accentLine),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SummaryMetric(text = QuantityFormatter.meals(mealCount))
            Spacer(Modifier.width(18.dp))
            SummaryMetric(text = QuantityFormatter.recipes(recipeCount))
            Spacer(Modifier.weight(1f))
            Text(
                text = "На неделю",
                style = MaterialTheme.typography.labelSmall,
                color = palette.tagSageInk,
            )
        }
    }
}

@Composable
private fun SummaryMetric(text: String) {
    val palette = LocalKfPalette.current
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = palette.accentPress,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CollectPreviewSheet(
    preview: ShoppingListPreview,
    includeBase: Boolean,
    keepChecked: Boolean,
    applying: Boolean,
    onIncludeBaseChange: (Boolean) -> Unit,
    onKeepCheckedChange: (Boolean) -> Unit,
    onApply: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalKfPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Text(
                text = "Собрать список",
                style = MaterialTheme.typography.headlineMedium,
                color = palette.ink,
            )
            Text(
                text = buildString {
                    append(QuantityFormatter.recipes(preview.recipeCount))
                    if (includeBase) append(" · ${preview.baseCount} из базы")
                },
                style = MaterialTheme.typography.bodySmall,
                color = palette.muted,
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PreviewStat(
                    value = "+${preview.addCount}",
                    label = "добавим",
                    color = palette.accent,
                    background = palette.accentSoft,
                )
                PreviewStat(
                    value = "~${preview.updateCount}",
                    label = "обновим",
                    color = palette.terracotta,
                    background = palette.tagPeach,
                )
                PreviewStat(
                    value = "−${preview.removeCount}",
                    label = "уберём",
                    color = palette.danger,
                    background = Color(0xFFF7E9E8),
                )
            }
            Spacer(Modifier.height(10.dp))
            PreviewOption(
                text = "Учесть базовую корзину",
                checked = includeBase,
                onCheckedChange = onIncludeBaseChange,
            )
            PreviewOption(
                text = "Сохранить отметки «куплено»",
                checked = keepChecked,
                onCheckedChange = onKeepCheckedChange,
            )
            Spacer(Modifier.height(8.dp))

            if (!preview.hasChanges) {
                Text(
                    text = "Список уже актуален",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.muted,
                    modifier = Modifier.padding(vertical = 14.dp),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 270.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (preview.toAdd.isNotEmpty()) {
                        item(key = "header-add") { PreviewSection("Добавим") }
                        items(preview.toAdd, key = { "add-${it.name}-${it.unit}" }) { item ->
                            PreviewItemRow(item = item, label = "Новое", color = palette.accent)
                        }
                    }
                    if (preview.toUpdate.isNotEmpty()) {
                        item(key = "header-update") { PreviewSection("Обновим") }
                        items(preview.toUpdate, key = { "update-${it.existingId}" }) { item ->
                            PreviewItemRow(item = item, label = "Обновится", color = palette.terracotta)
                        }
                    }
                    if (preview.toRemove.isNotEmpty()) {
                        item(key = "header-remove") { PreviewSection("Уберём") }
                        items(preview.toRemove, key = { "remove-${it.id}" }) { item ->
                            PreviewRemoveRow(item)
                        }
                    }
                }
            }

            if (preview.missingRecipeCount > 0) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Не найдено рецептов: ${preview.missingRecipeCount}",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.danger,
                )
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = "Получится ${QuantityFormatter.products(preview.totalCount)}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = palette.ink,
            )
            Spacer(Modifier.height(8.dp))
            if (preview.hasChanges) {
                KfPrimaryButton(
                    text = if (applying) {
                        "Собираю список"
                    } else {
                        "Собрать ${QuantityFormatter.products(preview.totalCount)}"
                    },
                    onClick = onApply,
                    icon = R.drawable.ic_basket,
                    loading = applying,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                KfSecondaryButton(
                    text = "Закрыть",
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun PreviewStat(value: String, label: String, color: Color, background: Color) {
    Surface(color = background, shape = RoundedCornerShape(10.dp)) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = color,
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = color.copy(alpha = 0.85f),
            )
        }
    }
}

@Composable
private fun PreviewOption(text: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val palette = LocalKfPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = CheckboxDefaults.colors(
                checkedColor = palette.accent,
                uncheckedColor = palette.borderStrong,
                checkmarkColor = Color.White,
            ),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.ink,
        )
    }
}

@Composable
private fun PreviewSection(title: String) {
    val palette = LocalKfPalette.current
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = palette.muted,
        modifier = Modifier.padding(top = 6.dp, bottom = 2.dp),
    )
}

@Composable
private fun PreviewItemRow(item: AggregatedItem, label: String, color: Color) {
    val palette = LocalKfPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = item.name,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = QuantityFormatter.format(item.qty, item.qtyMax, item.unit),
                style = MaterialTheme.typography.labelSmall,
                color = palette.muted,
            )
        }
        KfTag(
            text = label,
            background = color.copy(alpha = 0.12f),
            color = color,
        )
    }
}

@Composable
private fun PreviewRemoveRow(item: ShoppingItem) {
    val palette = LocalKfPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = item.name,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = QuantityFormatter.format(item.qty, item.qtyMax, item.unit),
                style = MaterialTheme.typography.labelSmall,
                color = palette.muted2,
            )
        }
        KfTag(
            text = "Уберётся",
            background = palette.danger.copy(alpha = 0.1f),
            color = palette.danger,
        )
    }
}

@Composable
private fun EmptySlotCard(slot: MealSlot, onAdd: () -> Unit) {
    val palette = LocalKfPalette.current
    Surface(
        onClick = onAdd,
        color = palette.surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, palette.border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.accentSoft),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_plus),
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = slot.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.ink,
                )
                Text(
                    text = "Добавить рецепт",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.muted,
                )
            }
            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = null,
                tint = palette.muted2,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun FilledSlotCard(entry: PlanEntry, onClick: () -> Unit) {
    val palette = LocalKfPalette.current
    Surface(
        onClick = onClick,
        color = palette.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, palette.border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.tagPeach),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(entry.dishGroup.iconRes()),
                    contentDescription = entry.dishGroup.title,
                    tint = palette.terracotta,
                    modifier = Modifier.size(28.dp),
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = entry.recipeTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.ink,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = buildString {
                        append(QuantityFormatter.portions(entry.servings))
                        entry.minutes?.let { append(" · $it мин") }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.muted,
                )
            }
            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = null,
                tint = palette.muted2,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun EntryDialog(
    entry: PlanEntry,
    onOpen: () -> Unit,
    onReplace: () -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalKfPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(entry.recipeTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "${entry.slot.title} · ${formatDate(entry.date)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.muted,
                )
                Text(
                    text = buildString {
                        append(QuantityFormatter.portions(entry.servings))
                        entry.minutes?.let { append(" · $it мин") }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.ink,
                )
                Text(
                    text = "${entry.ingredientCount} ингредиентов",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.muted,
                )
            }
        },
        confirmButton = {
            Row {
                TextButton(onClick = onReplace) {
                    Text("Заменить", color = palette.accent)
                }
                TextButton(onClick = onOpen) {
                    Text("Открыть", color = palette.accent)
                }
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onRemove) {
                    Text("Убрать", color = palette.danger)
                }
                TextButton(onClick = onDismiss) {
                    Text("Закрыть", color = palette.muted)
                }
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecipePickerSheet(
    slot: MealSlot,
    date: String,
    recipes: List<Recipe>,
    onDismiss: () -> Unit,
    onPick: (Recipe) -> Unit,
) {
    val palette = LocalKfPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }
    val filtered = remember(recipes, query) {
        val needle = query.trim().lowercase()
        if (needle.isEmpty()) {
            recipes
        } else {
            recipes.filter { recipe ->
                recipe.title.lowercase().contains(needle) ||
                    recipe.ingredients.any { it.name.lowercase().contains(needle) }
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Text(
                text = "Добавить в ${slot.title.lowercase()}",
                style = MaterialTheme.typography.headlineMedium,
                color = palette.ink,
            )
            Text(
                text = formatDate(date),
                style = MaterialTheme.typography.bodySmall,
                color = palette.muted,
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Найти рецепт") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null,
                        tint = palette.muted2,
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = palette.accent,
                    unfocusedBorderColor = palette.border,
                    focusedContainerColor = palette.surface,
                    unfocusedContainerColor = palette.surface,
                    cursorColor = palette.accent,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(10.dp))
            if (filtered.isEmpty()) {
                Text(
                    text = "Рецепты не найдены",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.muted,
                    modifier = Modifier.padding(vertical = 20.dp),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(filtered, key = { it.id }) { recipe ->
                        RecipeOption(recipe = recipe, onClick = { onPick(recipe) })
                    }
                }
            }
        }
    }
}

@Composable
private fun RecipeOption(recipe: Recipe, onClick: () -> Unit) {
    val palette = LocalKfPalette.current
    Surface(
        onClick = onClick,
        color = palette.surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, palette.border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.tagPeach),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(recipe.dishGroup.iconRes()),
                    contentDescription = recipe.dishGroup.title,
                    tint = palette.terracotta,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = recipe.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = buildString {
                        append(QuantityFormatter.portions(recipe.servings))
                        recipe.totalMinutes?.let { append(" · $it мин") }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.muted,
                )
            }
            Icon(
                painter = painterResource(R.drawable.ic_plus),
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

private fun formatDate(date: String): String {
    val parsed = runCatching { LocalDate.parse(date) }.getOrNull() ?: return date
    return parsed.format(DateTimeFormatter.ofPattern("d MMMM, EEEE", Locale.forLanguageTag("ru")))
}

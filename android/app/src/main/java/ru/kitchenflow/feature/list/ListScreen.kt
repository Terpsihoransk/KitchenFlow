package ru.kitchenflow.feature.list

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.kitchenflow.R
import ru.kitchenflow.core.designsystem.KfAwaitingBanner
import ru.kitchenflow.core.designsystem.KfEmptyState
import ru.kitchenflow.core.designsystem.KfTag
import ru.kitchenflow.core.designsystem.LocalKfPalette
import ru.kitchenflow.core.domain.Category
import ru.kitchenflow.core.domain.DateRangeFormatter
import ru.kitchenflow.core.domain.ItemSource
import ru.kitchenflow.core.domain.QuantityFormatter
import ru.kitchenflow.core.domain.ShoppingItem
import ru.kitchenflow.core.domain.ShoppingList
import ru.kitchenflow.core.domain.ShoppingListSummary
import ru.kitchenflow.core.domain.SourceType
import ru.kitchenflow.core.domain.Unit as ProductUnit
import ru.kitchenflow.core.data.sync.SyncStatus

private const val DEFAULT_LIST_TITLE = "Покупки"

@Composable
fun ListScreen(
    onSoon: (String) -> Unit,
    onShare: (String?) -> Unit,
    viewModel: ListViewModel = hiltViewModel(),
) {
    val palette = LocalKfPalette.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedItem by remember { mutableStateOf<ShoppingItem?>(null) }
    var showAdd by remember { mutableStateOf(false) }
    var showCreateList by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<ShoppingListSummary?>(null) }
    var menuExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { message -> onSoon(message) }
    }

    val activeList = state.activeList
    val list = state.list

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Покупки",
                        style = MaterialTheme.typography.headlineLarge,
                        color = palette.ink,
                    )
                    Text(
                        text = listSubtitle(list, activeList),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.muted,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (activeList?.isOwner == true) {
                        Box {
                            Surface(
                                onClick = { menuExpanded = true },
                                color = palette.surface,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, palette.border),
                                modifier = Modifier.size(40.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.MoreVert,
                                        contentDescription = "Действия со списком",
                                        tint = palette.ink,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Удалить список", color = palette.danger) },
                                    onClick = {
                                        menuExpanded = false
                                        deleteTarget = activeList
                                    },
                                )
                            }
                        }
                    }
                    Surface(
                        onClick = { if (!state.refreshing) viewModel.refresh() },
                        color = palette.surface,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier.size(40.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (state.refreshing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = palette.accent,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.Refresh,
                                    contentDescription = "Синхронизировать",
                                    tint = palette.ink,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                        }
                    }
                    Surface(
                        onClick = { onShare(state.activeListId) },
                        color = palette.surface,
                        shape = RoundedCornerShape(12.dp),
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
                }
            }

            if (state.lists.isNotEmpty() || list != null) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(state.lists, key = { it.id }) { summary ->
                        FilterPill(
                            label = summary.chipTitle(),
                            selected = summary.id == state.activeListId,
                            onClick = { viewModel.selectList(summary.id) },
                        )
                    }
                    item(key = "create-list") {
                        FilterPill(
                            label = "+ Список",
                            selected = false,
                            accent = true,
                            onClick = { showCreateList = true },
                        )
                    }
                }
            }

            if (state.migrationAwaiting) {
                KfAwaitingBanner(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                )
            }

            if (list == null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = palette.accent)
                }
            } else if (list.items.isEmpty()) {
                KfEmptyState(
                    icon = R.drawable.ic_basket,
                    title = "Список пуст",
                    message = "Соберите список из плана или добавьте продукт",
                    primaryText = if (state.canEdit) "Добавить продукт" else null,
                    onPrimary = { showAdd = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                )
            } else {
                ProgressCard(list, state.refreshing, state.syncStatus)
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(ListFilter.entries) { filter ->
                        FilterPill(
                            label = filter.label,
                            selected = state.filter == filter,
                            onClick = { viewModel.setFilter(filter) },
                        )
                    }
                }

                val filtered = when (state.filter) {
                    ListFilter.ALL -> list.items
                    ListFilter.REMAINING -> list.items.filterNot { it.checked }
                    ListFilter.BOUGHT -> list.items.filter { it.checked }
                }
                val groups = filtered
                    .groupBy { it.category }
                    .toList()
                    .sortedBy { it.first.order }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 84.dp),
                ) {
                    if (filtered.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 48.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = if (state.filter == ListFilter.BOUGHT) {
                                        "Пока ничего не куплено"
                                    } else {
                                        "Всё куплено"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.muted,
                                )
                            }
                        }
                    }
                    groups.forEach { (category, items) ->
                        item(key = "header-${category.name}") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 10.dp, bottom = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = category.title.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.muted,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = items.size.toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.muted2,
                                )
                            }
                        }
                        items(items, key = { it.id }) { item ->
                            ShoppingItemRow(
                                item = item,
                                onToggle = { viewModel.toggle(item.id) },
                                onOpen = { selectedItem = item },
                            )
                        }
                    }
                }
            }
        }

        if (state.canEdit) Surface(
            onClick = { showAdd = true },
            color = palette.accent,
            contentColor = Color.White,
            shape = CircleShape,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(18.dp)
                .size(52.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(R.drawable.ic_plus),
                    contentDescription = "Добавить продукт",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }

    selectedItem?.let { item ->
        ItemDialog(
            item = item,
            onDismiss = { selectedItem = null },
            onSave = { name, qty, unit ->
                viewModel.update(item.id, name, qty, unit)
                selectedItem = null
            },
            onDelete = {
                viewModel.delete(item.id)
                selectedItem = null
            },
        )
    }

    if (showAdd) {
        AddItemDialog(
            lists = state.lists,
            initialListId = state.activeListId,
            onDismiss = { showAdd = false },
            onAdd = { name, qty, unit, listId ->
                viewModel.add(name, qty, unit, listId)
                showAdd = false
            },
        )
    }

    if (showCreateList) {
        CreateListDialog(
            onDismiss = { showCreateList = false },
            onCreate = { title ->
                viewModel.createList(title)
                showCreateList = false
            },
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Удалить список?") },
            text = {
                Text("«${target.chipTitle()}» и все продукты в нём будут удалены у всех участников.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteList(target.id)
                        deleteTarget = null
                    },
                ) {
                    Text("Удалить", color = palette.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text("Отмена", color = palette.muted)
                }
            },
        )
    }
}

private fun listSubtitle(list: ShoppingList?, active: ShoppingListSummary?): String = when {
    list == null -> "Загрузка…"
    active != null -> "${active.chipTitle()} · ${DateRangeFormatter.period(list.periodStart, list.periodEnd)}"
    else -> DateRangeFormatter.period(list.periodStart, list.periodEnd)
}

private fun ShoppingListSummary.chipTitle(): String = when {
    title.isNotBlank() && title != DEFAULT_LIST_TITLE -> title
    isFamily -> "Семья"
    isOwner -> "Личный"
    else -> "Общий список"
}

@Composable
private fun ProgressCard(list: ShoppingList, refreshing: Boolean, syncStatus: SyncStatus) {
    val palette = LocalKfPalette.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        color = palette.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, palette.border),
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = "Куплено ${list.checkedCount} из ${list.totalCount}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.ink,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "${(list.progress * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.accent,
                )
            }
            Spacer(Modifier.height(7.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(CircleShape)
                    .background(palette.progressTrack),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(list.progress.coerceIn(0f, 1f))
                        .height(7.dp)
                        .clip(CircleShape)
                        .background(palette.accent),
                )
            }
            Spacer(Modifier.height(7.dp))
            Row {
                Text(
                    text = "Осталось ${QuantityFormatter.products(list.remainingCount)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.muted,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = when {
                        refreshing -> "Синхронизация…"
                        syncStatus == SyncStatus.OFFLINE -> "Офлайн"
                        syncStatus == SyncStatus.SAVING -> "Сохраняется…"
                        else -> "Синхронизировано"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.muted2,
                )
            }
        }
    }
}

@Composable
private fun FilterPill(
    label: String,
    selected: Boolean,
    accent: Boolean = false,
    onClick: () -> Unit,
) {
    val palette = LocalKfPalette.current
    Surface(
        onClick = onClick,
        color = if (selected) palette.accent else palette.surface,
        contentColor = when {
            selected -> Color.White
            accent -> palette.accentPress
            else -> palette.muted
        },
        shape = RoundedCornerShape(9.dp),
        border = BorderStroke(1.dp, if (selected) palette.accent else palette.border),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun ShoppingItemRow(
    item: ShoppingItem,
    onToggle: () -> Unit,
    onOpen: () -> Unit,
) {
    val palette = LocalKfPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .padding(top = 1.dp)
                .size(22.dp)
                .clip(CircleShape)
                .background(if (item.checked) palette.accent else palette.surface)
                .border(
                    width = 1.5.dp,
                    color = if (item.checked) palette.accent else palette.borderStrong,
                    shape = CircleShape,
                )
                .clickable(onClick = onToggle),
            contentAlignment = Alignment.Center,
        ) {
            if (item.checked) {
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
        Spacer(Modifier.width(9.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = item.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (item.checked) palette.muted else palette.ink,
                textDecoration = if (item.checked) TextDecoration.LineThrough else null,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (item.sources.isNotEmpty()) {
                Spacer(Modifier.height(5.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    item.sources.take(3).forEach { source ->
                        val colors = sourceColors(source)
                        KfTag(text = source.title, background = colors.first, color = colors.second)
                    }
                    if (item.sources.size > 3) {
                        KfTag(
                            text = "+${item.sources.size - 3}",
                            background = palette.tagNeutral,
                            color = palette.tagNeutralInk,
                        )
                    }
                }
            }
            if (item.checked && item.checkedBy != null) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "Купил(а) ${item.checkedBy}",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.accent,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = QuantityFormatter.format(item.qty, item.qtyMax, item.unit),
            style = MaterialTheme.typography.labelMedium,
            color = if (item.checked) palette.muted2 else palette.muted,
            maxLines = 1,
        )
    }
}

@Composable
private fun sourceColors(source: ItemSource): Pair<Color, Color> {
    val palette = LocalKfPalette.current
    return when (source.type) {
        SourceType.BASE -> palette.tagSage to palette.tagSageInk
        SourceType.MANUAL -> palette.tagNeutral to palette.tagNeutralInk
        SourceType.RECIPE -> when (source.colorIndex.mod(6)) {
            0 -> palette.tagMint to palette.tagMintInk
            1 -> palette.tagPeach to palette.tagPeachInk
            2 -> palette.tagLilac to palette.tagLilacInk
            3 -> palette.tagSky to palette.tagSkyInk
            4 -> palette.tagSage to palette.tagSageInk
            else -> palette.tagNeutral to palette.tagNeutralInk
        }
    }
}

@Composable
private fun ItemDialog(
    item: ShoppingItem,
    onDismiss: () -> Unit,
    onSave: (String, Double?, ProductUnit) -> Unit,
    onDelete: () -> Unit,
) {
    val palette = LocalKfPalette.current
    var name by remember(item.id) { mutableStateOf(item.name) }
    var qty by remember(item.id) { mutableStateOf(qtyInput(item.qty)) }
    var unit by remember(item.id) { mutableStateOf(item.unit) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Пункт списка") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Название") },
                    singleLine = true,
                    colors = dialogFieldColors(),
                    shape = RoundedCornerShape(10.dp),
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = qty,
                        onValueChange = { qty = it },
                        label = { Text("Кол-во") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                        colors = dialogFieldColors(),
                        shape = RoundedCornerShape(10.dp),
                    )
                    Box(Modifier.weight(1f)) {
                        UnitPicker(unit = unit, onSelect = { unit = it })
                    }
                }
                if (item.sources.isNotEmpty()) {
                    item.sources.forEach { source ->
                        Text(
                            text = "Источник: ${source.title}",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.ink,
                        )
                    }
                }
                if (item.checked && item.checkedBy != null) {
                    Text(
                        text = "Купил(а): ${item.checkedBy}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.accent,
                    )
                }
            }
        },
        confirmButton = {
            Row {
                TextButton(onClick = onDelete) {
                    Text("Удалить", color = palette.danger)
                }
                TextButton(
                    onClick = {
                        onSave(name, qty.replace(',', '.').toDoubleOrNull(), unit)
                    },
                    enabled = name.isNotBlank(),
                ) {
                    Text("Сохранить", color = palette.accent)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена", color = palette.muted)
            }
        },
    )
}

private fun qtyInput(value: Double?): String {
    if (value == null) return ""
    return if (value % 1.0 == 0.0) {
        value.toInt().toString()
    } else {
        value.toString().replace('.', ',')
    }
}

@Composable
private fun UnitPicker(unit: ProductUnit, onSelect: (ProductUnit) -> Unit) {
    val palette = LocalKfPalette.current
    var expanded by remember { mutableStateOf(false) }

    Box {
        Surface(
            onClick = { expanded = true },
            color = palette.surface,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, palette.border),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = unit.label,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.ink,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Icon(
                    imageVector = Icons.Outlined.ArrowDropDown,
                    contentDescription = "Выбрать единицу",
                    tint = palette.ink,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            ProductUnit.entries.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.label) },
                    onClick = {
                        onSelect(option)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
private fun ListPicker(
    lists: List<ShoppingListSummary>,
    selected: ShoppingListSummary?,
    onSelect: (String) -> Unit,
) {
    val palette = LocalKfPalette.current
    var expanded by remember { mutableStateOf(false) }

    Box {
        Surface(
            onClick = { expanded = true },
            color = palette.surface,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, palette.border),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_basket),
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = selected?.chipTitle() ?: "Текущий список",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.ink,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Icon(
                    imageVector = Icons.Outlined.ArrowDropDown,
                    contentDescription = "Выбрать список",
                    tint = palette.ink,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            lists.forEach { summary ->
                DropdownMenuItem(
                    text = { Text(summary.chipTitle()) },
                    onClick = {
                        onSelect(summary.id)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
private fun AddItemDialog(
    lists: List<ShoppingListSummary>,
    initialListId: String?,
    onDismiss: () -> Unit,
    onAdd: (String, Double?, ProductUnit, String?) -> Unit,
) {
    val palette = LocalKfPalette.current
    var name by remember { mutableStateOf("") }
    var qty by remember { mutableStateOf("") }
    var unit by remember { mutableStateOf(ProductUnit.PIECE) }
    var targetListId by remember { mutableStateOf(initialListId ?: lists.firstOrNull()?.id) }
    val targetList = lists.firstOrNull { it.id == targetListId }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Новый продукт") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Название") },
                        singleLine = true,
                        modifier = Modifier.weight(1.5f),
                        colors = dialogFieldColors(),
                        shape = RoundedCornerShape(10.dp),
                    )
                    OutlinedTextField(
                        value = qty,
                        onValueChange = { qty = it },
                        label = { Text("Кол-во") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                        colors = dialogFieldColors(),
                        shape = RoundedCornerShape(10.dp),
                    )
                }
                UnitPicker(unit = unit, onSelect = { unit = it })
                if (lists.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Куда добавить",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.muted,
                        )
                        ListPicker(
                            lists = lists,
                            selected = targetList,
                            onSelect = { targetListId = it },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onAdd(
                        name,
                        qty.replace(',', '.').toDoubleOrNull(),
                        unit,
                        targetListId,
                    )
                },
                enabled = name.isNotBlank(),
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
private fun CreateListDialog(
    onDismiss: () -> Unit,
    onCreate: (String) -> Unit,
) {
    val palette = LocalKfPalette.current
    var title by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Новый список") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Название") },
                    placeholder = { Text("Например, «Дача»") },
                    singleLine = true,
                    colors = dialogFieldColors(),
                    shape = RoundedCornerShape(10.dp),
                )
                Text(
                    text = "Список появится у вас и станет активным.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.muted,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onCreate(title) },
                enabled = title.isNotBlank(),
            ) {
                Text("Создать", color = palette.accent)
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
private fun dialogFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = LocalKfPalette.current.accent,
    unfocusedBorderColor = LocalKfPalette.current.border,
    focusedLabelColor = LocalKfPalette.current.accent,
    unfocusedLabelColor = LocalKfPalette.current.muted,
    cursorColor = LocalKfPalette.current.accent,
    focusedContainerColor = LocalKfPalette.current.surface,
    unfocusedContainerColor = LocalKfPalette.current.surface,
)

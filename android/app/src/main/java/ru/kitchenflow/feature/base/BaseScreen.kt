package ru.kitchenflow.feature.base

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.kitchenflow.R
import ru.kitchenflow.core.designsystem.KfEmptyState
import ru.kitchenflow.core.designsystem.LocalKfPalette
import ru.kitchenflow.core.domain.BaseItem
import ru.kitchenflow.core.domain.QuantityFormatter
import ru.kitchenflow.core.domain.Unit as ProductUnit

@Composable
fun BaseScreen(
    onSoon: (String) -> Unit,
    viewModel: BaseBasketViewModel = hiltViewModel(),
) {
    val palette = LocalKfPalette.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showAdd by remember { mutableStateOf(false) }
    var selectedItem by remember { mutableStateOf<BaseItem?>(null) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { message -> onSoon(message) }
    }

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
                        text = "Базовая корзина",
                        style = MaterialTheme.typography.headlineLarge,
                        color = palette.ink,
                    )
                    Text(
                        text = "Постоянные покупки",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.muted,
                    )
                }
                Surface(
                    onClick = { onSoon("Шеринг базы появится в следующем шаге") },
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

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                color = palette.accentSoft,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, palette.accentLine),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "Добавлять в новые списки",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.accentPress,
                        )
                        Text(
                            text = "${state.includedCount} из ${state.items.size} продуктов включены",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.tagSageInk,
                        )
                    }
                    Icon(
                        painter = painterResource(R.drawable.ic_basket),
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }

            val groups = state.items
                .groupBy { it.category }
                .toList()
                .sortedBy { it.first.order }

            if (state.items.isEmpty()) {
                KfEmptyState(
                    icon = R.drawable.ic_box,
                    title = "База пуста",
                    message = "Добавьте продукты, которые покупаете регулярно",
                    primaryText = "Добавить продукт",
                    onPrimary = { showAdd = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 84.dp),
                ) {
                    groups.forEach { (category, items) ->
                        item(key = "header-${category.name}") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 12.dp, bottom = 2.dp),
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
                            BaseItemRow(
                                item = item,
                                onToggle = { viewModel.toggle(item.id) },
                                onOpen = { selectedItem = item },
                            )
                        }
                    }
                }
            }
        }

        Surface(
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

    if (showAdd) {
        AddBaseItemDialog(
            onDismiss = { showAdd = false },
            onAdd = { name, qty, unit ->
                viewModel.add(name, qty, unit)
                showAdd = false
            },
        )
    }

    selectedItem?.let { item ->
        EditBaseItemDialog(
            item = item,
            onDismiss = { selectedItem = null },
            onSave = { name, qty, unit ->
                viewModel.update(item, name, qty, unit)
                selectedItem = null
            },
            onDelete = {
                viewModel.delete(item.id)
                selectedItem = null
            },
        )
    }
}

@Composable
private fun BaseItemRow(item: BaseItem, onToggle: () -> Unit, onOpen: () -> Unit) {
    val palette = LocalKfPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(if (item.includeByDefault) palette.accent else palette.surface)
                .border(
                    width = 1.5.dp,
                    color = if (item.includeByDefault) palette.accent else palette.borderStrong,
                    shape = CircleShape,
                )
                .clickable(onClick = onToggle),
            contentAlignment = Alignment.Center,
        ) {
            if (item.includeByDefault) {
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
                color = palette.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (item.note != null) {
                Text(
                    text = item.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.muted,
                )
            }
        }
        Text(
            text = QuantityFormatter.format(item.qty, item.qtyMax, item.unit),
            style = MaterialTheme.typography.labelMedium,
            color = palette.muted,
        )
    }
}

@Composable
private fun AddBaseItemDialog(
    onDismiss: () -> Unit,
    onAdd: (String, Double?, ProductUnit) -> Unit,
) {
    val palette = LocalKfPalette.current
    var name by remember { mutableStateOf("") }
    var qty by remember { mutableStateOf("") }
    var unit by remember { mutableStateOf(ProductUnit.PIECE) }
    var expanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Новый продукт базы") },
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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                    Box {
                        Surface(
                            onClick = { expanded = true },
                            color = palette.surface,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, palette.border),
                            modifier = Modifier.padding(top = 8.dp),
                        ) {
                            Text(
                                text = unit.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.ink,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 9.dp),
                            )
                        }
                        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                            ProductUnit.entries.forEach { item ->
                                DropdownMenuItem(
                                    text = { Text(item.label) },
                                    onClick = {
                                        unit = item
                                        expanded = false
                                    },
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onAdd(name, qty.replace(',', '.').toDoubleOrNull(), unit) },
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
private fun EditBaseItemDialog(
    item: BaseItem,
    onDismiss: () -> Unit,
    onSave: (String, Double?, ProductUnit) -> Unit,
    onDelete: () -> Unit,
) {
    val palette = LocalKfPalette.current
    var name by remember(item.id) { mutableStateOf(item.name) }
    var qty by remember(item.id) { mutableStateOf(baseQtyInput(item.qty)) }
    var unit by remember(item.id) { mutableStateOf(item.unit) }
    var expanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Продукт базы") },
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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                    Box {
                        Surface(
                            onClick = { expanded = true },
                            color = palette.surface,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, palette.border),
                            modifier = Modifier.padding(top = 8.dp),
                        ) {
                            Text(
                                text = unit.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.ink,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 9.dp),
                            )
                        }
                        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                            ProductUnit.entries.forEach { option ->
                                DropdownMenuItem(
                                    text = { Text(option.label) },
                                    onClick = {
                                        unit = option
                                        expanded = false
                                    },
                                )
                            }
                        }
                    }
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

private fun baseQtyInput(value: Double?): String {
    if (value == null) return ""
    return if (value % 1.0 == 0.0) {
        value.toInt().toString()
    } else {
        value.toString().replace('.', ',')
    }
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

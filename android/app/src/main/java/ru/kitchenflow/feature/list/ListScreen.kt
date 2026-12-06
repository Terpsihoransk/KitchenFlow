package ru.kitchenflow.feature.list

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ru.kitchenflow.R
import ru.kitchenflow.core.designsystem.KfEmptyState
import ru.kitchenflow.core.designsystem.KfScreenHeader

@Composable
fun ListScreen(
    onSoon: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        KfScreenHeader(
            title = stringResource(R.string.list_title),
            subtitle = "Семья · 8–14 декабря",
        )
        KfEmptyState(
            icon = R.drawable.ic_basket,
            title = stringResource(R.string.list_empty_title),
            message = stringResource(R.string.list_empty_message),
            primaryText = stringResource(R.string.list_from_plan),
            onPrimary = { onSoon("Сборка из плана появится в следующем спринте") },
            secondaryText = stringResource(R.string.list_add_product),
            onSecondary = { onSoon("Добавление продукта появится в следующем спринте") },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(bottom = 16.dp),
        )
    }
}

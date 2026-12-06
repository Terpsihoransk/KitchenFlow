package ru.kitchenflow.feature.base

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import ru.kitchenflow.R
import ru.kitchenflow.core.designsystem.KfPlaceholderScreen

@Composable
fun BaseScreen(modifier: Modifier = Modifier) {
    KfPlaceholderScreen(
        icon = R.drawable.ic_box,
        title = stringResource(R.string.base_title),
        subtitle = "Постоянные покупки",
        message = stringResource(R.string.base_placeholder),
        modifier = modifier,
    )
}

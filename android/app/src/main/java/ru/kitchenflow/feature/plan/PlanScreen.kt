package ru.kitchenflow.feature.plan

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import ru.kitchenflow.R
import ru.kitchenflow.core.designsystem.KfPlaceholderScreen

@Composable
fun PlanScreen(modifier: Modifier = Modifier) {
    KfPlaceholderScreen(
        icon = R.drawable.ic_calendar,
        title = stringResource(R.string.plan_title),
        subtitle = "Неделя 8–14 декабря",
        message = stringResource(R.string.plan_placeholder),
        modifier = modifier,
    )
}

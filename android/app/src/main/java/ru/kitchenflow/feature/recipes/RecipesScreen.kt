package ru.kitchenflow.feature.recipes

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import ru.kitchenflow.R
import ru.kitchenflow.core.designsystem.KfPlaceholderScreen

@Composable
fun RecipesScreen(modifier: Modifier = Modifier) {
    KfPlaceholderScreen(
        icon = R.drawable.ic_book,
        title = stringResource(R.string.recipes_title),
        subtitle = "Личные и общие рецепты",
        message = stringResource(R.string.recipes_placeholder),
        modifier = modifier,
    )
}

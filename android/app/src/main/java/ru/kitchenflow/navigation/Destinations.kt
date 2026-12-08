package ru.kitchenflow.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import ru.kitchenflow.R

object Routes {
    const val RECIPE_DETAIL = "recipe/{recipeId}"
    const val RECIPE_EDITOR = "recipe/{recipeId}/edit"

    fun recipeDetail(recipeId: String) = "recipe/$recipeId"
    fun recipeEditor(recipeId: String) = "recipe/$recipeId/edit"
}

enum class TopDestination(
    val route: String,
    @StringRes val label: Int,
    @DrawableRes val icon: Int,
) {
    LIST("list", R.string.tab_list, R.drawable.ic_basket),
    RECIPES("recipes", R.string.tab_recipes, R.drawable.ic_book),
    PLAN("plan", R.string.tab_plan, R.drawable.ic_calendar),
    BASE("base", R.string.tab_base, R.drawable.ic_box),
    FAMILY("family", R.string.tab_family, R.drawable.ic_users),
}

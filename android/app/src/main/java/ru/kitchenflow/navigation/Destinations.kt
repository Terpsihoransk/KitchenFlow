package ru.kitchenflow.navigation

import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import ru.kitchenflow.R
import ru.kitchenflow.core.domain.ShareEntityType

object Routes {
    const val RECIPE_DETAIL = "recipe/{recipeId}"
    const val RECIPE_EDITOR = "recipe/{recipeId}/edit"

    /** «Семья и друзья» для конкретной сущности: из кнопок «Поделиться» на экранах. */
    const val FAMILY = "family?entityType={entityType}&entityId={entityId}"

    fun recipeDetail(recipeId: String) = "recipe/$recipeId"
    fun recipeEditor(recipeId: String) = "recipe/$recipeId/edit"

    fun family(
        entityType: ShareEntityType = ShareEntityType.LIST,
        entityId: String? = null,
    ): String {
        val base = "family?entityType=${entityType.name}"
        val id = entityId?.takeIf { it.isNotBlank() }?.let(Uri::encode) ?: return base
        return "$base&entityId=$id"
    }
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

package ru.kitchenflow.feature.recipes

import androidx.annotation.DrawableRes
import ru.kitchenflow.R
import ru.kitchenflow.core.domain.DishGroup

@DrawableRes
fun DishGroup.iconRes(): Int = when (this) {
    DishGroup.SOUP -> R.drawable.ic_soup
    DishGroup.SALAD -> R.drawable.ic_salad
    DishGroup.APPETIZER -> R.drawable.ic_appetizer
    DishGroup.MAIN -> R.drawable.ic_main
    DishGroup.BAKING -> R.drawable.ic_baking
    DishGroup.DESSERT -> R.drawable.ic_dessert
    DishGroup.DRINK -> R.drawable.ic_drink
    DishGroup.OTHER -> R.drawable.ic_other
}

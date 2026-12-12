package ru.kitchenflow.core.data.demo

import ru.kitchenflow.core.domain.BaseItem
import ru.kitchenflow.core.domain.Category
import ru.kitchenflow.core.domain.Unit

object DemoBaseBasket {
    val items: List<BaseItem> = listOf(
        BaseItem("base-bread", "Хлеб", qty = 1.0, unit = Unit.PIECE, category = Category.BAKERY),
        BaseItem("base-baguette", "Багет", qty = 1.0, unit = Unit.PIECE, category = Category.BAKERY, includeByDefault = false),
        BaseItem("base-milk", "Молоко", qty = 1.0, unit = Unit.LITER, category = Category.DAIRY),
        BaseItem("base-eggs", "Яйца", qty = 10.0, unit = Unit.PIECE, category = Category.DAIRY),
        BaseItem("base-cheese", "Сыр", qty = 200.0, unit = Unit.GRAM, category = Category.DAIRY),
        BaseItem("base-apples", "Яблоки", qty = 1.0, unit = Unit.KILOGRAM, category = Category.PRODUCE),
        BaseItem("base-bananas", "Бананы", qty = 1.0, unit = Unit.KILOGRAM, category = Category.PRODUCE),
        BaseItem("base-toilet-paper", "Туалетная бумага", qty = 8.0, unit = Unit.PIECE, category = Category.HOUSEHOLD),
        BaseItem("base-dish-soap", "Средство для посуды", qty = 1.0, unit = Unit.PIECE, category = Category.HOUSEHOLD, includeByDefault = false),
    )
}

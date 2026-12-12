package ru.kitchenflow.core.data.demo

import ru.kitchenflow.core.domain.Category
import ru.kitchenflow.core.domain.ItemSource
import ru.kitchenflow.core.domain.ShoppingItem
import ru.kitchenflow.core.domain.ShoppingList
import ru.kitchenflow.core.domain.SourceType
import ru.kitchenflow.core.domain.Unit

object DemoShoppingList {
    private val borscht = ItemSource(SourceType.RECIPE, "demo-borscht", "Борщ", 1)
    private val salad = ItemSource(SourceType.RECIPE, "demo-salad", "Салат с фетой", 0)
    private val pasta = ItemSource(SourceType.RECIPE, "demo-pasta", "Паста карбонара", 2)
    private val base = ItemSource(SourceType.BASE, "base", "База", 6)
    private val manual = ItemSource(SourceType.MANUAL, "manual", "Вручную", 7)

    val list: ShoppingList = ShoppingList(
        id = "demo-list",
        title = "Покупки",
        periodStart = "2026-12-07",
        periodEnd = "2026-12-13",
        items = listOf(
            ShoppingItem(
                id = "item-tomato",
                name = "Помидоры черри",
                qty = 400.0,
                unit = Unit.GRAM,
                category = Category.PRODUCE,
                sources = listOf(borscht, salad),
            ),
            ShoppingItem(
                id = "item-carrot",
                name = "Морковь",
                qty = 1.0,
                unit = Unit.KILOGRAM,
                category = Category.PRODUCE,
                sources = listOf(borscht, base),
            ),
            ShoppingItem(
                id = "item-avocado",
                name = "Авокадо",
                qty = 2.0,
                unit = Unit.PIECE,
                checked = true,
                checkedBy = "Максим",
                category = Category.PRODUCE,
                sources = listOf(salad, manual),
            ),
            ShoppingItem(
                id = "item-onion",
                name = "Лук репчатый",
                qty = 3.0,
                unit = Unit.PIECE,
                category = Category.PRODUCE,
                sources = listOf(borscht, base),
            ),
            ShoppingItem(
                id = "item-garlic",
                name = "Чеснок",
                qty = 1.0,
                unit = Unit.CLOVE,
                category = Category.PRODUCE,
                sources = listOf(borscht, salad, pasta),
            ),
            ShoppingItem(
                id = "item-milk",
                name = "Молоко",
                qty = 1.0,
                unit = Unit.LITER,
                checked = true,
                checkedBy = "Аня",
                category = Category.DAIRY,
                sources = listOf(base),
            ),
            ShoppingItem(
                id = "item-eggs",
                name = "Яйца",
                qty = 10.0,
                unit = Unit.PIECE,
                category = Category.DAIRY,
                sources = listOf(pasta, base),
            ),
            ShoppingItem(
                id = "item-parmesan",
                name = "Пармезан",
                qty = 60.0,
                unit = Unit.GRAM,
                category = Category.DAIRY,
                sources = listOf(pasta),
            ),
            ShoppingItem(
                id = "item-spaghetti",
                name = "Спагетти",
                qty = 400.0,
                unit = Unit.GRAM,
                category = Category.PANTRY,
                sources = listOf(pasta),
            ),
            ShoppingItem(
                id = "item-bread",
                name = "Хлеб",
                qty = 1.0,
                unit = Unit.PIECE,
                checked = true,
                checkedBy = "Аня",
                category = Category.BAKERY,
                sources = listOf(base),
            ),
            ShoppingItem(
                id = "item-paper",
                name = "Туалетная бумага",
                qty = 8.0,
                unit = Unit.PIECE,
                category = Category.HOUSEHOLD,
                sources = listOf(base),
            ),
            ShoppingItem(
                id = "item-sour-cream",
                name = "Сметана",
                qty = 300.0,
                unit = Unit.GRAM,
                category = Category.DAIRY,
                sources = listOf(borscht),
            ),
        ).sortedWith(compareBy({ it.category.order }, { it.name })),
    )
}

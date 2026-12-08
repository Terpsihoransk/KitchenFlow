package ru.kitchenflow.core.data.demo

import java.time.Instant
import ru.kitchenflow.core.domain.DishGroup
import ru.kitchenflow.core.domain.Ingredient
import ru.kitchenflow.core.domain.NoteType
import ru.kitchenflow.core.domain.Recipe
import ru.kitchenflow.core.domain.RecipeNote
import ru.kitchenflow.core.domain.RecipeStep
import ru.kitchenflow.core.domain.Unit

object DemoRecipes {
    private val updated = Instant.parse("2026-12-06T10:00:00Z")
    private val owner = "demo-user"
    private val family = listOf(owner, "max", "mama")

    val all: List<Recipe> = listOf(
        Recipe(
            id = "demo-pasta",
            ownerUid = owner,
            memberUids = family,
            title = "Паста карбонара",
            description = "Гуанчале, желтки, пармезан. Никаких сливок — только перец и немного воды от пасты.",
            servings = 2,
            prepMinutes = 10,
            cookMinutes = 15,
            dishGroup = DishGroup.MAIN,
            ingredients = listOf(
                ing("pasta-spaghetti", "Спагетти", 200.0, Unit.GRAM),
                ing("pasta-guanciale", "Гуанчале", 120.0, Unit.GRAM, note = "или панчетта"),
                ing("pasta-eggs", "Яйца", 3.0, Unit.PIECE, note = "2 желтка + 1 целое"),
                ing("pasta-parmesan", "Пармезан", 60.0, Unit.GRAM, note = "мелко натереть"),
                ing("pasta-pecorino", "Пекорино Романо", 40.0, Unit.GRAM),
                ing("pasta-pepper", "Чёрный перец", null, Unit.TO_TASTE),
                ing("pasta-salt", "Соль", null, Unit.TO_TASTE),
                ing("pasta-water", "Вода от пасты", 100.0, Unit.MILLILITER),
            ),
            steps = listOf(
                step("pasta-s1", 1, "Поставить воду, посолить и отварить спагетти до аль денте."),
                step("pasta-s2", 2, "Обжарить гуанчале без масла, пока не вытопится жир."),
                step("pasta-s3", 3, "Смешать желтки с пармезаном, пекорино и большим количеством перца."),
                step("pasta-s4", 4, "Соединить пасту с гуанчале, снять с огня и вмешать сырно-яичную смесь."),
                step("pasta-s5", 5, "Добавить воду от пасты до кремовой текстуры и сразу подать."),
            ),
            notes = listOf(
                RecipeNote(
                    id = "pasta-n1",
                    type = NoteType.VIDEO,
                    title = "Видео: соус без сливок",
                    url = "https://www.youtube.com/",
                    order = 0,
                ),
                RecipeNote(
                    id = "pasta-n2",
                    type = NoteType.LINK,
                    title = "Оригинал рецепта",
                    url = "https://www.seriouseats.com/",
                    order = 1,
                ),
            ),
            tags = listOf("Ужин", "Быстро", "Итальянская"),
            updatedAt = updated,
            createdAt = updated,
        ),
        Recipe(
            id = "demo-borscht",
            ownerUid = owner,
            memberUids = listOf(owner),
            title = "Борщ с говядиной",
            description = "Наваристый борщ на говядине. На следующий день становится только лучше.",
            servings = 6,
            prepMinutes = 20,
            cookMinutes = 100,
            dishGroup = DishGroup.SOUP,
            ingredients = listOf(
                ing("borscht-beef", "Говядина", 600.0, Unit.GRAM, note = "на кости"),
                ing("borscht-beet", "Свёкла", 2.0, Unit.PIECE),
                ing("borscht-cabbage", "Капуста", 300.0, Unit.GRAM),
                ing("borscht-potato", "Картофель", 4.0, Unit.PIECE),
                ing("borscht-carrot", "Морковь", 1.0, Unit.PIECE),
                ing("borscht-onion", "Лук", 1.0, Unit.PIECE),
                ing("borscht-tomato", "Томатная паста", 2.0, Unit.TABLESPOON),
                ing("borscht-sour-cream", "Сметана", 150.0, Unit.GRAM),
                ing("borscht-salt", "Соль", null, Unit.TO_TASTE),
            ),
            steps = listOf(
                step("borscht-s1", 1, "Сварить бульон из говядины, снимая пену."),
                step("borscht-s2", 2, "Добавить картофель и капусту, варить до полуготовности."),
                step("borscht-s3", 3, "Обжарить лук, морковь и свёклу с томатной пастой."),
                step("borscht-s4", 4, "Добавить зажарку в бульон, посолить и дать настояться."),
            ),
            notes = listOf(
                RecipeNote(
                    id = "borscht-n1",
                    type = NoteType.TEXT,
                    title = "Совет",
                    text = "Свёклу можно запечь заранее — вкус будет глубже.",
                    order = 0,
                ),
            ),
            tags = listOf("Обед", "На неделю", "Русская"),
            updatedAt = updated.minusSeconds(86_400),
            createdAt = updated.minusSeconds(86_400),
        ),
        Recipe(
            id = "demo-salad",
            ownerUid = owner,
            memberUids = family,
            title = "Салат с фетой и черри",
            description = "Свежий салат на скорую руку: черри, огурец, фета и лимонная заправка.",
            servings = 2,
            prepMinutes = 10,
            cookMinutes = 0,
            dishGroup = DishGroup.SALAD,
            ingredients = listOf(
                ing("salad-tomato", "Помидоры черри", 200.0, Unit.GRAM),
                ing("salad-cucumber", "Огурец", 1.0, Unit.PIECE),
                ing("salad-feta", "Фета", 100.0, Unit.GRAM),
                ing("salad-oil", "Оливковое масло", 2.0, Unit.TABLESPOON),
                ing("salad-lemon", "Лимон", 0.5, Unit.PIECE),
                ing("salad-salt", "Соль", null, Unit.TO_TASTE),
            ),
            steps = listOf(
                step("salad-s1", 1, "Нарезать черри пополам, огурец — крупными кусками."),
                step("salad-s2", 2, "Добавить фету и перемешать с маслом и лимонным соком."),
                step("salad-s3", 3, "Посолить и подать сразу."),
            ),
            notes = listOf(
                RecipeNote(
                    id = "salad-n1",
                    type = NoteType.LINK,
                    title = "Заправка для салата",
                    url = "https://www.seriouseats.com/",
                    order = 0,
                ),
            ),
            tags = listOf("Ужин", "Быстро", "Летнее"),
            updatedAt = updated.minusSeconds(172_800),
            createdAt = updated.minusSeconds(172_800),
        ),
        Recipe(
            id = "demo-oatmeal",
            ownerUid = owner,
            memberUids = listOf(owner),
            title = "Овсянка с ягодами",
            description = "Быстрый завтрак: овсянка на молоке, ягоды и ложка мёда.",
            servings = 2,
            prepMinutes = 5,
            cookMinutes = 10,
            dishGroup = DishGroup.OTHER,
            ingredients = listOf(
                ing("oat-flakes", "Овсяные хлопья", 100.0, Unit.GRAM),
                ing("oat-milk", "Молоко", 300.0, Unit.MILLILITER),
                ing("oat-berries", "Ягоды", 100.0, Unit.GRAM),
                ing("oat-honey", "Мёд", 1.0, Unit.TABLESPOON),
                ing("oat-salt", "Соль", null, Unit.PINCH),
            ),
            steps = listOf(
                step("oat-s1", 1, "Довести молоко до кипения, добавить хлопья и соль."),
                step("oat-s2", 2, "Варить 7–10 минут, помешивая."),
                step("oat-s3", 3, "Добавить ягоды и мёд."),
            ),
            notes = emptyList(),
            tags = listOf("Завтрак", "Быстро"),
            updatedAt = updated.minusSeconds(259_200),
            createdAt = updated.minusSeconds(259_200),
        ),
    )

    private fun ing(
        id: String,
        name: String,
        qty: Double?,
        unit: Unit,
        note: String? = null,
    ) = Ingredient(id = id, name = name, qty = qty, unit = unit, note = note)

    private fun step(id: String, order: Int, text: String) = RecipeStep(id = id, order = order, text = text)
}

package ru.kitchenflow.feature.recipes

import org.junit.Assert.assertEquals
import org.junit.Test
import ru.kitchenflow.core.domain.DishGroup
import ru.kitchenflow.core.domain.Recipe

class RecipesFilterTest {

    @Test
    fun `no group returns every recipe in the original order`() {
        val recipes = listOf(
            recipe("pasta", DishGroup.MAIN, "Паста карбонара"),
            recipe("borscht", DishGroup.SOUP, "Борщ"),
            recipe("salad", DishGroup.SALAD, "Салат"),
        )

        val result = filterRecipes(recipes, "", null)

        assertEquals(listOf("pasta", "borscht", "salad"), result.map { it.id })
    }

    @Test
    fun `dish group keeps only recipes of that group`() {
        val recipes = listOf(
            recipe("pasta", DishGroup.MAIN, "Паста карбонара"),
            recipe("borscht", DishGroup.SOUP, "Борщ"),
            recipe("soup-puree", DishGroup.SOUP, "Крем-суп"),
        )

        val result = filterRecipes(recipes, "", DishGroup.SOUP)

        assertEquals(listOf("borscht", "soup-puree"), result.map { it.id })
    }

    @Test
    fun `query works together with the dish group`() {
        val recipes = listOf(
            recipe("pasta", DishGroup.MAIN, "Паста карбонара"),
            recipe("borscht", DishGroup.SOUP, "Борщ с говядиной"),
            recipe("soup-puree", DishGroup.SOUP, "Крем-суп из тыквы"),
        )

        val byTitle = filterRecipes(recipes, "суп", DishGroup.SOUP)
        assertEquals(listOf("soup-puree"), byTitle.map { it.id })

        val wrongGroup = filterRecipes(recipes, "суп", DishGroup.MAIN)
        assertEquals(emptyList<String>(), wrongGroup.map { it.id })
    }

    private fun recipe(id: String, group: DishGroup, title: String) = Recipe(
        id = id,
        ownerUid = "owner",
        memberUids = listOf("owner"),
        title = title,
        description = "",
        servings = 2,
        prepMinutes = null,
        cookMinutes = null,
        dishGroup = group,
        ingredients = emptyList(),
        steps = emptyList(),
        notes = emptyList(),
        tags = emptyList(),
    )
}

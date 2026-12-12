package ru.kitchenflow.core.domain

enum class UnitGroup { MASS, VOLUME, COUNT, SPOON, TO_TASTE }

enum class Unit(val group: UnitGroup, val label: String) {
    GRAM(UnitGroup.MASS, "г"),
    KILOGRAM(UnitGroup.MASS, "кг"),
    MILLILITER(UnitGroup.VOLUME, "мл"),
    LITER(UnitGroup.VOLUME, "л"),
    PIECE(UnitGroup.COUNT, "шт"),
    PACK(UnitGroup.COUNT, "упак."),
    CUP(UnitGroup.COUNT, "стакан"),
    CAN(UnitGroup.COUNT, "банка"),
    BUNCH(UnitGroup.COUNT, "пучок"),
    CLOVE(UnitGroup.COUNT, "зубчик"),
    SLICE(UnitGroup.COUNT, "ломтик"),
    TABLESPOON(UnitGroup.SPOON, "ст. л."),
    TEASPOON(UnitGroup.SPOON, "ч. л."),
    PINCH(UnitGroup.SPOON, "щепотка"),
    TO_TASTE(UnitGroup.TO_TASTE, "по вкусу"),
}

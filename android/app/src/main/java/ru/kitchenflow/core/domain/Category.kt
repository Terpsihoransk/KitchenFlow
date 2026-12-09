package ru.kitchenflow.core.domain

enum class Category(val title: String, val order: Int) {
    PRODUCE("Овощи и фрукты", 0),
    DAIRY("Молочное и яйца", 1),
    MEAT("Мясо и рыба", 2),
    BAKERY("Хлеб и выпечка", 3),
    PANTRY("Бакалея", 4),
    FROZEN("Замороженное", 5),
    DRINKS("Напитки", 6),
    HOUSEHOLD("Дом и прочее", 7),
    OTHER("Другое", 8),
}

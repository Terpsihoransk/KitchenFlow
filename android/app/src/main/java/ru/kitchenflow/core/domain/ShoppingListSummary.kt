package ru.kitchenflow.core.domain

/** Краткие сведения о списке покупок для переключателя списков. */
data class ShoppingListSummary(
    val id: String,
    val title: String,
    val isOwner: Boolean,
    val memberCount: Int,
) {
    val isPersonal: Boolean get() = isOwner && memberCount <= 1
    val isFamily: Boolean get() = memberCount > 1
}

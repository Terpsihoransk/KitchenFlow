package ru.kitchenflow.core.domain

data class BaseItem(
    val id: String,
    val name: String,
    val normalizedName: String = ProductNameNormalizer.normalize(name),
    val qty: Double?,
    val qtyMax: Double? = null,
    val unit: Unit,
    val category: Category,
    val includeByDefault: Boolean = true,
    val note: String? = null,
)

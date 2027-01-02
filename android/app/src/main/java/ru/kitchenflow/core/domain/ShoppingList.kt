package ru.kitchenflow.core.domain

data class ShoppingList(
    val id: String,
    val title: String,
    val periodStart: String,
    val periodEnd: String,
    val items: List<ShoppingItem>,
    val role: ShareRole = ShareRole.OWNER,
    val migrationAwaiting: Boolean = false,
) {
    val checkedCount: Int get() = items.count { it.checked }
    val totalCount: Int get() = items.size
    val remainingCount: Int get() = totalCount - checkedCount
    val progress: Float get() = if (totalCount == 0) 0f else checkedCount.toFloat() / totalCount
    val canEdit: Boolean get() = role != ShareRole.VIEWER && !migrationAwaiting
}

data class ShoppingItem(
    val id: String,
    val name: String,
    val normalizedName: String = ProductNameNormalizer.normalize(name),
    val qty: Double?,
    val qtyMax: Double? = null,
    val unit: Unit,
    val checked: Boolean = false,
    val checkedBy: String? = null,
    val category: Category = Category.OTHER,
    val sources: List<ItemSource> = emptyList(),
    val note: String? = null,
    val removedByUser: Boolean = false,
)

data class ItemSource(
    val type: SourceType,
    val id: String,
    val title: String,
    val colorIndex: Int = 0,
)

enum class SourceType { RECIPE, BASE, MANUAL }

package ru.kitchenflow.core.data.firestore

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import ru.kitchenflow.core.domain.BaseItem
import ru.kitchenflow.core.domain.Category
import ru.kitchenflow.core.domain.ProductNameNormalizer
import ru.kitchenflow.core.domain.Unit

data class BaseItemDto(
    val id: String = "",
    val name: String = "",
    val normalizedName: String = "",
    val qty: Double? = null,
    val qtyMax: Double? = null,
    val unit: String = Unit.PIECE.name,
    val category: String = Category.OTHER.name,
    val includeByDefault: Boolean = true,
    val frequency: String = "WEEKLY",
    val note: String? = null,
    val sortOrder: Int = 0,
    val updatedAt: Timestamp? = null,
    val deleted: Boolean = false,
) {
    fun toDomain(): BaseItem = BaseItem(
        id = id,
        name = name,
        normalizedName = normalizedName.ifBlank { ProductNameNormalizer.normalize(name) },
        qty = qty,
        qtyMax = qtyMax,
        unit = runCatching { Unit.valueOf(unit) }.getOrDefault(Unit.PIECE),
        category = runCatching { Category.valueOf(category) }.getOrDefault(Category.OTHER),
        includeByDefault = includeByDefault,
        note = note?.takeIf { it.isNotBlank() },
    )

    fun toMap(): Map<String, Any?> = mapOf(
        "name" to name,
        "normalizedName" to normalizedName.ifBlank { ProductNameNormalizer.normalize(name) },
        "qty" to qty,
        "qtyMax" to qtyMax,
        "unit" to unit,
        "category" to category,
        "includeByDefault" to includeByDefault,
        "frequency" to frequency,
        "note" to note,
        "sortOrder" to sortOrder,
        "updatedAt" to (updatedAt ?: Timestamp.now()),
        "deleted" to deleted,
    )

    companion object {
        fun fromSnapshot(snapshot: DocumentSnapshot): BaseItemDto {
            val data = snapshot.data.orEmpty()
            return BaseItemDto(
                id = snapshot.id,
                name = data["name"] as? String ?: "",
                normalizedName = data["normalizedName"] as? String ?: "",
                qty = (data["qty"] as? Number)?.toDouble(),
                qtyMax = (data["qtyMax"] as? Number)?.toDouble(),
                unit = data["unit"] as? String ?: Unit.PIECE.name,
                category = data["category"] as? String ?: Category.OTHER.name,
                includeByDefault = data["includeByDefault"] as? Boolean ?: true,
                frequency = data["frequency"] as? String ?: "WEEKLY",
                note = data["note"] as? String,
                sortOrder = (data["sortOrder"] as? Number)?.toInt() ?: 0,
                updatedAt = data["updatedAt"] as? Timestamp,
                deleted = data["deleted"] as? Boolean ?: false,
            )
        }
    }
}

fun BaseItem.toDto(): BaseItemDto = BaseItemDto(
    id = id,
    name = name,
    normalizedName = normalizedName,
    qty = qty,
    qtyMax = qtyMax,
    unit = unit.name,
    category = category.name,
    includeByDefault = includeByDefault,
    note = note,
    updatedAt = Timestamp.now(),
)

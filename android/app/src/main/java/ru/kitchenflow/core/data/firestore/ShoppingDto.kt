package ru.kitchenflow.core.data.firestore

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import java.util.Date
import ru.kitchenflow.core.domain.Category
import ru.kitchenflow.core.domain.ItemSource
import ru.kitchenflow.core.domain.ProductNameNormalizer
import ru.kitchenflow.core.domain.ShoppingItem
import ru.kitchenflow.core.domain.ShoppingList
import ru.kitchenflow.core.domain.SourceType
import ru.kitchenflow.core.domain.Unit

data class ShoppingListDto(
    val id: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val roles: Map<String, String> = emptyMap(),
    val title: String = "Покупки",
    val periodStart: String = "",
    val periodEnd: String = "",
    val status: String = "ACTIVE",
    val planId: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
    val deleted: Boolean = false,
) {
    fun toDomain(items: List<ShoppingItem>): ShoppingList = ShoppingList(
        id = id,
        title = title,
        periodStart = periodStart,
        periodEnd = periodEnd,
        items = items,
    )

    fun toMap(): Map<String, Any?> = mapOf(
        "ownerUid" to ownerUid,
        "memberUids" to memberUids,
        "roles" to roles,
        "title" to title,
        "periodStart" to periodStart,
        "periodEnd" to periodEnd,
        "status" to status,
        "planId" to planId,
        "createdAt" to (createdAt ?: Timestamp.now()),
        "updatedAt" to (updatedAt ?: Timestamp.now()),
        "deleted" to deleted,
    )

    companion object {
        fun fromSnapshot(snapshot: DocumentSnapshot): ShoppingListDto {
            val data = snapshot.data.orEmpty()
            return ShoppingListDto(
                id = snapshot.id,
                ownerUid = data["ownerUid"] as? String ?: "",
                memberUids = (data["memberUids"] as? List<*>)?.filterIsInstance<String>() ?: emptyList(),
                roles = (data["roles"] as? Map<*, *>)
                    ?.entries
                    ?.associate { it.key.toString() to it.value.toString() }
                    ?: emptyMap(),
                title = data["title"] as? String ?: "Покупки",
                periodStart = data["periodStart"] as? String ?: "",
                periodEnd = data["periodEnd"] as? String ?: "",
                status = data["status"] as? String ?: "ACTIVE",
                planId = data["planId"] as? String,
                createdAt = data["createdAt"] as? Timestamp,
                updatedAt = data["updatedAt"] as? Timestamp,
                deleted = data["deleted"] as? Boolean ?: false,
            )
        }
    }
}

data class ShoppingItemDto(
    val id: String = "",
    val name: String = "",
    val normalizedName: String = "",
    val qty: Double? = null,
    val qtyMax: Double? = null,
    val unit: String = Unit.PIECE.name,
    val checked: Boolean = false,
    val checkedBy: String? = null,
    val checkedAt: Timestamp? = null,
    val note: String? = null,
    val category: String = Category.OTHER.name,
    val sources: List<Map<String, Any?>> = emptyList(),
    val removedByUser: Boolean = false,
    val sortOrder: Int = 0,
    val updatedAt: Timestamp? = null,
    val updatedBy: String = "",
    val deleted: Boolean = false,
) {
    fun toDomain(): ShoppingItem = ShoppingItem(
        id = id,
        name = name,
        normalizedName = normalizedName.ifBlank { ProductNameNormalizer.normalize(name) },
        qty = qty,
        qtyMax = qtyMax,
        unit = runCatching { Unit.valueOf(unit) }.getOrDefault(Unit.PIECE),
        checked = checked,
        checkedBy = checkedBy?.takeIf { it.isNotBlank() },
        category = runCatching { Category.valueOf(category) }.getOrDefault(Category.OTHER),
        sources = sources.mapNotNull { ItemSourceDto.fromMap(it)?.toDomain() },
        note = note?.takeIf { it.isNotBlank() },
        removedByUser = removedByUser,
    )

    fun toMap(): Map<String, Any?> = mapOf(
        "name" to name,
        "normalizedName" to normalizedName.ifBlank { ProductNameNormalizer.normalize(name) },
        "qty" to qty,
        "qtyMax" to qtyMax,
        "unit" to unit,
        "checked" to checked,
        "checkedBy" to checkedBy,
        "checkedAt" to checkedAt,
        "note" to note,
        "category" to category,
        "sources" to sources,
        "removedByUser" to removedByUser,
        "sortOrder" to sortOrder,
        "updatedAt" to (updatedAt ?: Timestamp.now()),
        "updatedBy" to updatedBy,
        "deleted" to deleted,
    )

    companion object {
        fun fromSnapshot(snapshot: DocumentSnapshot): ShoppingItemDto {
            val data = snapshot.data.orEmpty()
            return ShoppingItemDto(
                id = snapshot.id,
                name = data["name"] as? String ?: "",
                normalizedName = data["normalizedName"] as? String ?: "",
                qty = (data["qty"] as? Number)?.toDouble(),
                qtyMax = (data["qtyMax"] as? Number)?.toDouble(),
                unit = data["unit"] as? String ?: Unit.PIECE.name,
                checked = data["checked"] as? Boolean ?: false,
                checkedBy = data["checkedBy"] as? String,
                checkedAt = data["checkedAt"] as? Timestamp,
                note = data["note"] as? String,
                category = data["category"] as? String ?: Category.OTHER.name,
                sources = data["sources"].asMapList(),
                removedByUser = data["removedByUser"] as? Boolean ?: false,
                sortOrder = (data["sortOrder"] as? Number)?.toInt() ?: 0,
                updatedAt = data["updatedAt"] as? Timestamp,
                updatedBy = data["updatedBy"] as? String ?: "",
                deleted = data["deleted"] as? Boolean ?: false,
            )
        }
    }
}

data class ItemSourceDto(
    val type: String = SourceType.MANUAL.name,
    val id: String = "",
    val title: String = "",
    val colorIndex: Int = 0,
) {
    fun toDomain(): ItemSource = ItemSource(
        type = runCatching { SourceType.valueOf(type) }.getOrDefault(SourceType.MANUAL),
        id = id,
        title = title,
        colorIndex = colorIndex,
    )

    fun toMap(): Map<String, Any?> = mapOf(
        "type" to type,
        "id" to id,
        "title" to title,
        "colorIndex" to colorIndex,
    )

    companion object {
        fun fromMap(map: Map<String, Any?>): ItemSourceDto? {
            val type = map["type"] as? String ?: return null
            return ItemSourceDto(
                type = type,
                id = map["id"] as? String ?: "",
                title = map["title"] as? String ?: "",
                colorIndex = (map["colorIndex"] as? Number)?.toInt() ?: 0,
            )
        }
    }
}

fun ShoppingItem.toDto(): ShoppingItemDto = ShoppingItemDto(
    id = id,
    name = name,
    normalizedName = normalizedName,
    qty = qty,
    qtyMax = qtyMax,
    unit = unit.name,
    checked = checked,
    checkedBy = checkedBy,
    note = note,
    category = category.name,
    sources = sources.map { it.toDto().toMap() },
    removedByUser = removedByUser,
    updatedAt = Timestamp.now(),
)

fun ItemSource.toDto(): ItemSourceDto = ItemSourceDto(
    type = type.name,
    id = id,
    title = title,
    colorIndex = colorIndex,
)

fun ShoppingList.toDto(
    ownerUid: String,
    memberUids: List<String>,
    roles: Map<String, String>,
    createdAt: Date? = null,
): ShoppingListDto = ShoppingListDto(
    id = id,
    ownerUid = ownerUid,
    memberUids = memberUids,
    roles = roles,
    title = title,
    periodStart = periodStart,
    periodEnd = periodEnd,
    createdAt = createdAt?.let { Timestamp(it) },
    updatedAt = Timestamp.now(),
)

private fun Any?.asMapList(): List<Map<String, Any?>> =
    (this as? List<*>)?.mapNotNull { item ->
        (item as? Map<*, *>)?.entries?.associate { it.key.toString() to it.value }
    } ?: emptyList()

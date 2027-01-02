package ru.kitchenflow.core.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "recipes", indices = [Index("updated_at")])
data class RecipeEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "owner_id")
    val ownerId: String,
    val title: String,
    val description: String,
    val servings: Int,
    @ColumnInfo(name = "prep_minutes")
    val prepMinutes: Int?,
    @ColumnInfo(name = "cook_minutes")
    val cookMinutes: Int?,
    @ColumnInfo(name = "dish_group")
    val dishGroup: String,
    @ColumnInfo(name = "tags_json")
    val tagsJson: String,
    @ColumnInfo(name = "payload_json")
    val payloadJson: String,
    @ColumnInfo(name = "photo_version")
    val photoVersion: Long,
    val role: String,
    @ColumnInfo(name = "migration_status")
    val migrationStatus: String?,
    val deleted: Boolean,
    val revision: Long,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
    val pending: Boolean,
)

@Entity(tableName = "lists", indices = [Index("updated_at")])
data class ListEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "owner_id")
    val ownerId: String,
    val title: String,
    @ColumnInfo(name = "period_start")
    val periodStart: String,
    @ColumnInfo(name = "period_end")
    val periodEnd: String,
    val status: String,
    @ColumnInfo(name = "plan_id")
    val planId: String?,
    val role: String,
    @ColumnInfo(name = "migration_status")
    val migrationStatus: String?,
    val deleted: Boolean,
    val revision: Long,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
    val pending: Boolean,
)

@Entity(tableName = "list_items", indices = [Index("list_id"), Index("updated_at")])
data class ListItemEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "list_id")
    val listId: String,
    val name: String,
    @ColumnInfo(name = "normalized_name")
    val normalizedName: String,
    val qty: Double?,
    @ColumnInfo(name = "qty_max")
    val qtyMax: Double?,
    val unit: String,
    val checked: Boolean,
    @ColumnInfo(name = "checked_by")
    val checkedBy: String?,
    @ColumnInfo(name = "checked_at")
    val checkedAt: Long?,
    val note: String,
    val category: String,
    @ColumnInfo(name = "sources_json")
    val sourcesJson: String,
    @ColumnInfo(name = "removed_by_user")
    val removedByUser: Boolean,
    @ColumnInfo(name = "sort_order")
    val sortOrder: Int,
    val deleted: Boolean,
    val revision: Long,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
    val pending: Boolean,
)

@Entity(tableName = "base_baskets", indices = [Index("updated_at")])
data class BaseBasketEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "owner_id")
    val ownerId: String,
    val title: String,
    val role: String,
    @ColumnInfo(name = "migration_status")
    val migrationStatus: String?,
    val deleted: Boolean,
    val revision: Long,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
    val pending: Boolean,
)

@Entity(tableName = "base_items", indices = [Index("base_id")])
data class BaseItemEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "base_id")
    val baseId: String,
    val name: String,
    @ColumnInfo(name = "normalized_name")
    val normalizedName: String,
    val qty: Double?,
    @ColumnInfo(name = "qty_max")
    val qtyMax: Double?,
    val unit: String,
    val category: String,
    @ColumnInfo(name = "include_by_default")
    val includeByDefault: Boolean,
    val frequency: String,
    val note: String,
    @ColumnInfo(name = "sort_order")
    val sortOrder: Int,
    val deleted: Boolean,
    val revision: Long,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
    val pending: Boolean,
)

@Entity(tableName = "plans", indices = [Index("updated_at")])
data class PlanEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "owner_id")
    val ownerId: String,
    val title: String,
    @ColumnInfo(name = "start_date")
    val startDate: String,
    @ColumnInfo(name = "end_date")
    val endDate: String,
    val role: String,
    @ColumnInfo(name = "migration_status")
    val migrationStatus: String?,
    val deleted: Boolean,
    val revision: Long,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
    val pending: Boolean,
)

@Entity(tableName = "plan_entries", indices = [Index("plan_id")])
data class PlanEntryEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "plan_id")
    val planId: String,
    val date: String,
    val slot: String,
    @ColumnInfo(name = "recipe_id")
    val recipeId: String?,
    @ColumnInfo(name = "recipe_title")
    val recipeTitle: String,
    @ColumnInfo(name = "dish_group")
    val dishGroup: String,
    val servings: Int,
    val minutes: Int?,
    @ColumnInfo(name = "ingredient_count")
    val ingredientCount: Int,
    val deleted: Boolean,
    val revision: Long,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
    val pending: Boolean,
)

@Entity(
    tableName = "memberships",
    primaryKeys = ["entity_type", "entity_id", "user_id"],
    indices = [Index("entity_type", "entity_id"), Index("user_id")],
)
data class MembershipEntity(
    @ColumnInfo(name = "entity_type")
    val entityType: String,
    @ColumnInfo(name = "entity_id")
    val entityId: String,
    @ColumnInfo(name = "user_id")
    val userId: String,
    val email: String?,
    @ColumnInfo(name = "display_name")
    val displayName: String?,
    val role: String,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
)

@Entity(
    tableName = "invites",
    primaryKeys = ["bucket", "id"],
    indices = [Index("bucket")],
)
data class InviteEntity(
    val bucket: String,
    val id: String,
    @ColumnInfo(name = "entity_type")
    val entityType: String,
    @ColumnInfo(name = "entity_id")
    val entityId: String,
    @ColumnInfo(name = "from_user_id")
    val fromUserId: String,
    @ColumnInfo(name = "from_email")
    val fromEmail: String?,
    @ColumnInfo(name = "from_display_name")
    val fromDisplayName: String?,
    @ColumnInfo(name = "to_email")
    val toEmail: String,
    val role: String,
    val status: String,
    @ColumnInfo(name = "expires_at")
    val expiresAt: Long,
    @ColumnInfo(name = "accepted_by")
    val acceptedBy: String?,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
)

@Entity(tableName = "outbox", indices = [Index("next_attempt_at")])
data class OutboxEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "entity_type")
    val entityType: String,
    @ColumnInfo(name = "entity_id")
    val entityId: String,
    @ColumnInfo(name = "parent_id")
    val parentId: String?,
    val method: String,
    val path: String,
    @ColumnInfo(name = "body_json")
    val bodyJson: String?,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    val attempts: Int = 0,
    @ColumnInfo(name = "next_attempt_at")
    val nextAttemptAt: Long = 0,
    @ColumnInfo(name = "last_error")
    val lastError: String? = null,
)

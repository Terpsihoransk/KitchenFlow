package ru.kitchenflow.core.network

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

@Serializable
data class ApiErrorDto(
    val code: String = "unknown_error",
    val message: String = "",
    val details: JsonObject? = null,
)

@Serializable
data class RegisterResponseDto(
    val status: String = "verification_sent",
    val user: UserDto,
)

@Serializable
data class IdentityDto(
    val provider: String = "email",
    val email: String? = null,
    @SerialName("created_at") val createdAt: String = "",
)

@Serializable
data class UserDto(
    val id: String = "",
    val email: String = "",
    @SerialName("display_name") val displayName: String = "",
    @SerialName("email_verified") val emailVerified: Boolean = true,
    @SerialName("created_at") val createdAt: String = "",
    val identities: List<IdentityDto> = emptyList(),
)

@Serializable
data class TokenPairDto(
    @SerialName("access_token") val accessToken: String,
    @SerialName("refresh_token") val refreshToken: String,
    @SerialName("token_type") val tokenType: String = "Bearer",
    @SerialName("expires_in") val expiresIn: Int = 0,
    @SerialName("expires_at") val expiresAt: String = "",
    val user: UserDto,
)

@Serializable
data class RecipePhotoDto(
    @SerialName("photo_version") val photoVersion: Long = 0,
)

@Serializable
data class RecipeDto(
    val id: String = "",
    @SerialName("owner_id") val ownerId: String = "",
    val title: String = "",
    @SerialName("dish_group") val dishGroup: String = "OTHER",
    @SerialName("cook_minutes") val cookMinutes: Int? = null,
    @SerialName("prep_minutes") val prepMinutes: Int? = null,
    val servings: Int = 1,
    val tags: List<String> = emptyList(),
    val description: String = "",
    val payload: JsonObject = JsonObject(emptyMap()),
    @SerialName("photo_version") val photoVersion: Long = 0,
    val deleted: Boolean = false,
    val revision: Long = 0,
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("updated_at") val updatedAt: String = "",
    val role: String = "reader",
    @SerialName("migration_status") val migrationStatus: String? = null,
)

@Serializable
data class ListDto(
    val id: String = "",
    @SerialName("owner_id") val ownerId: String = "",
    val title: String = "",
    @SerialName("period_start") val periodStart: String = "",
    @SerialName("period_end") val periodEnd: String = "",
    val status: String = "ACTIVE",
    @SerialName("plan_id") val planId: String? = null,
    val deleted: Boolean = false,
    val revision: Long = 0,
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("updated_at") val updatedAt: String = "",
    val role: String = "reader",
    @SerialName("migration_status") val migrationStatus: String? = null,
)

@Serializable
data class ListItemDto(
    val id: String = "",
    @SerialName("list_id") val listId: String = "",
    val name: String = "",
    @SerialName("normalized_name") val normalizedName: String = "",
    val qty: Double? = null,
    @SerialName("qty_max") val qtyMax: Double? = null,
    val unit: String = "PIECE",
    val checked: Boolean = false,
    @SerialName("checked_by") val checkedBy: String? = null,
    @SerialName("checked_at") val checkedAt: String? = null,
    val note: String = "",
    val category: String = "OTHER",
    val sources: List<JsonObject> = emptyList(),
    @SerialName("removed_by_user") val removedByUser: Boolean = false,
    @SerialName("sort_order") val sortOrder: Int = 0,
    val deleted: Boolean = false,
    val revision: Long = 0,
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("updated_at") val updatedAt: String = "",
)

@Serializable
data class BaseBasketDto(
    val id: String = "",
    @SerialName("owner_id") val ownerId: String = "",
    val title: String = "",
    val deleted: Boolean = false,
    val revision: Long = 0,
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("updated_at") val updatedAt: String = "",
    val role: String = "reader",
    @SerialName("migration_status") val migrationStatus: String? = null,
)

@Serializable
data class BaseItemDto(
    val id: String = "",
    @SerialName("base_id") val baseId: String = "",
    val name: String = "",
    @SerialName("normalized_name") val normalizedName: String = "",
    val qty: Double? = null,
    @SerialName("qty_max") val qtyMax: Double? = null,
    val unit: String = "PIECE",
    val category: String = "OTHER",
    @SerialName("include_by_default") val includeByDefault: Boolean = true,
    val frequency: String = "WEEKLY",
    val note: String = "",
    @SerialName("sort_order") val sortOrder: Int = 0,
    val deleted: Boolean = false,
    val revision: Long = 0,
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("updated_at") val updatedAt: String = "",
)

@Serializable
data class PlanDto(
    val id: String = "",
    @SerialName("owner_id") val ownerId: String = "",
    val title: String = "",
    @SerialName("start_date") val startDate: String = "",
    @SerialName("end_date") val endDate: String = "",
    val deleted: Boolean = false,
    val revision: Long = 0,
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("updated_at") val updatedAt: String = "",
    val role: String = "reader",
    @SerialName("migration_status") val migrationStatus: String? = null,
)

@Serializable
data class PlanEntryDto(
    val id: String = "",
    @SerialName("plan_id") val planId: String = "",
    val date: String = "",
    val slot: String = "BREAKFAST",
    @SerialName("recipe_id") val recipeId: String? = null,
    @SerialName("recipe_title") val recipeTitle: String = "",
    @SerialName("dish_group") val dishGroup: String = "OTHER",
    val servings: Int = 1,
    val minutes: Int? = null,
    @SerialName("ingredient_count") val ingredientCount: Int = 0,
    val deleted: Boolean = false,
    val revision: Long = 0,
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("updated_at") val updatedAt: String = "",
)

@Serializable
data class MembershipDto(
    @SerialName("entity_type") val entityType: String = "list",
    @SerialName("entity_id") val entityId: String = "",
    @SerialName("user_id") val userId: String = "",
    val email: String? = null,
    @SerialName("display_name") val displayName: String? = null,
    val role: String = "reader",
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("updated_at") val updatedAt: String = "",
)

@Serializable
data class SyncSnapshotDto(
    @SerialName("server_time") val serverTime: String = "",
    val recipes: List<RecipeDto> = emptyList(),
    val lists: List<ListDto> = emptyList(),
    @SerialName("list_items") val listItems: List<ListItemDto> = emptyList(),
    @SerialName("base_baskets") val baseBaskets: List<BaseBasketDto> = emptyList(),
    @SerialName("base_items") val baseItems: List<BaseItemDto> = emptyList(),
    val plans: List<PlanDto> = emptyList(),
    @SerialName("plan_entries") val planEntries: List<PlanEntryDto> = emptyList(),
    val memberships: List<MembershipDto> = emptyList(),
)

@Serializable
data class InviteDto(
    val id: String = "",
    @SerialName("entity_type") val entityType: String = "list",
    @SerialName("entity_id") val entityId: String = "",
    @SerialName("from_user_id") val fromUserId: String = "",
    @SerialName("from_email") val fromEmail: String? = null,
    @SerialName("from_display_name") val fromDisplayName: String? = null,
    @SerialName("to_email") val toEmail: String = "",
    val role: String = "reader",
    val status: String = "pending",
    @SerialName("expires_at") val expiresAt: String = "",
    @SerialName("accepted_by") val acceptedBy: String? = null,
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("updated_at") val updatedAt: String = "",
)

@Serializable
data class InviteListsDto(
    val incoming: List<InviteDto> = emptyList(),
    val sent: List<InviteDto> = emptyList(),
)

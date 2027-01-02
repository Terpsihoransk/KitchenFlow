package ru.kitchenflow.core.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface LocalDao {
    @Query("SELECT * FROM recipes WHERE deleted = 0 ORDER BY updated_at DESC")
    fun observeRecipes(): Flow<List<RecipeEntity>>

    @Query("SELECT * FROM recipes WHERE id = :id LIMIT 1")
    fun observeRecipe(id: String): Flow<RecipeEntity?>

    @Query("SELECT * FROM recipes WHERE id = :id LIMIT 1")
    suspend fun getRecipe(id: String): RecipeEntity?

    @Query("SELECT * FROM recipes WHERE deleted = 0 ORDER BY updated_at DESC")
    suspend fun getActiveRecipes(): List<RecipeEntity>

    @Query("SELECT * FROM recipes WHERE pending = 1")
    suspend fun getPendingRecipes(): List<RecipeEntity>

    @Query("SELECT id FROM recipes WHERE pending = 1")
    suspend fun pendingRecipeIds(): List<String>

    @Query("SELECT * FROM recipes")
    suspend fun getAllRecipes(): List<RecipeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecipes(items: List<RecipeEntity>)

    @Query("DELETE FROM recipes WHERE pending = 0")
    suspend fun deleteNonPendingRecipes()

    @Update
    suspend fun updateRecipe(item: RecipeEntity)

    @Query("DELETE FROM recipes")
    suspend fun clearRecipes()

    @Query("SELECT * FROM lists WHERE deleted = 0 ORDER BY updated_at DESC")
    fun observeLists(): Flow<List<ListEntity>>

    @Query("SELECT * FROM lists WHERE id = :id LIMIT 1")
    fun observeList(id: String): Flow<ListEntity?>

    @Query("SELECT * FROM lists WHERE id = :id LIMIT 1")
    suspend fun getList(id: String): ListEntity?

    @Query("SELECT * FROM lists WHERE deleted = 0 ORDER BY updated_at DESC")
    suspend fun getActiveLists(): List<ListEntity>

    @Query("SELECT id FROM lists WHERE pending = 1")
    suspend fun pendingListIds(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLists(items: List<ListEntity>)

    @Query("DELETE FROM lists WHERE pending = 0")
    suspend fun deleteNonPendingLists()

    @Update
    suspend fun updateList(item: ListEntity)

    @Query("DELETE FROM lists")
    suspend fun clearLists()

    @Query("SELECT * FROM list_items WHERE list_id = :listId AND deleted = 0 ORDER BY updated_at DESC")
    fun observeListItems(listId: String): Flow<List<ListItemEntity>>

    @Query("SELECT * FROM list_items WHERE id = :id LIMIT 1")
    suspend fun getListItem(id: String): ListItemEntity?

    @Query("SELECT * FROM list_items WHERE list_id = :listId")
    suspend fun getListItems(listId: String): List<ListItemEntity>

    @Query("SELECT id FROM list_items WHERE pending = 1")
    suspend fun pendingListItemIds(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertListItems(items: List<ListItemEntity>)

    @Query("DELETE FROM list_items WHERE pending = 0")
    suspend fun deleteNonPendingListItems()

    @Update
    suspend fun updateListItem(item: ListItemEntity)

    @Query("DELETE FROM list_items")
    suspend fun clearListItems()

    @Query("SELECT * FROM base_baskets WHERE deleted = 0 ORDER BY updated_at DESC")
    fun observeBaseBaskets(): Flow<List<BaseBasketEntity>>

    @Query("SELECT * FROM base_baskets WHERE id = :id LIMIT 1")
    suspend fun getBaseBasket(id: String): BaseBasketEntity?

    @Query("SELECT * FROM base_baskets WHERE deleted = 0 ORDER BY updated_at DESC")
    suspend fun getActiveBaseBaskets(): List<BaseBasketEntity>

    @Query("SELECT id FROM base_baskets WHERE pending = 1")
    suspend fun pendingBaseIds(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBaseBaskets(items: List<BaseBasketEntity>)

    @Query("DELETE FROM base_baskets WHERE pending = 0")
    suspend fun deleteNonPendingBaseBaskets()

    @Update
    suspend fun updateBaseBasket(item: BaseBasketEntity)

    @Query("DELETE FROM base_baskets")
    suspend fun clearBaseBaskets()

    @Query("SELECT * FROM base_items WHERE base_id = :baseId AND deleted = 0 ORDER BY updated_at DESC")
    fun observeBaseItems(baseId: String): Flow<List<BaseItemEntity>>

    @Query("SELECT * FROM base_items WHERE base_id = :baseId AND deleted = 0")
    suspend fun getBaseItems(baseId: String): List<BaseItemEntity>

    @Query("SELECT * FROM base_items WHERE id = :id LIMIT 1")
    suspend fun getBaseItem(id: String): BaseItemEntity?

    @Query("SELECT id FROM base_items WHERE pending = 1")
    suspend fun pendingBaseItemIds(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBaseItems(items: List<BaseItemEntity>)

    @Query("DELETE FROM base_items WHERE pending = 0")
    suspend fun deleteNonPendingBaseItems()

    @Update
    suspend fun updateBaseItem(item: BaseItemEntity)

    @Query("DELETE FROM base_items")
    suspend fun clearBaseItems()

    @Query("SELECT * FROM plans WHERE deleted = 0 ORDER BY updated_at DESC")
    fun observePlans(): Flow<List<PlanEntity>>

    @Query("SELECT * FROM plans WHERE id = :id LIMIT 1")
    suspend fun getPlan(id: String): PlanEntity?

    @Query("SELECT * FROM plans WHERE deleted = 0 ORDER BY updated_at DESC")
    suspend fun getActivePlans(): List<PlanEntity>

    @Query("SELECT id FROM plans WHERE pending = 1")
    suspend fun pendingPlanIds(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlans(items: List<PlanEntity>)

    @Query("DELETE FROM plans WHERE pending = 0")
    suspend fun deleteNonPendingPlans()

    @Update
    suspend fun updatePlan(item: PlanEntity)

    @Query("DELETE FROM plans")
    suspend fun clearPlans()

    @Query("SELECT * FROM plan_entries WHERE plan_id = :planId AND deleted = 0 ORDER BY date, slot")
    fun observePlanEntries(planId: String): Flow<List<PlanEntryEntity>>

    @Query("SELECT * FROM plan_entries WHERE plan_id = :planId AND deleted = 0")
    suspend fun getPlanEntries(planId: String): List<PlanEntryEntity>

    @Query("SELECT * FROM plan_entries WHERE id = :id LIMIT 1")
    suspend fun getPlanEntry(id: String): PlanEntryEntity?

    @Query("SELECT id FROM plan_entries WHERE pending = 1")
    suspend fun pendingPlanEntryIds(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlanEntries(items: List<PlanEntryEntity>)

    @Query("DELETE FROM plan_entries WHERE pending = 0")
    suspend fun deleteNonPendingPlanEntries()

    @Update
    suspend fun updatePlanEntry(item: PlanEntryEntity)

    @Query("DELETE FROM plan_entries")
    suspend fun clearPlanEntries()

    @Query("SELECT * FROM memberships")
    fun observeAllMemberships(): Flow<List<MembershipEntity>>

    @Query("SELECT * FROM memberships WHERE entity_type = :entityType AND entity_id = :entityId")
    fun observeMemberships(entityType: String, entityId: String): Flow<List<MembershipEntity>>

    @Query("SELECT * FROM memberships WHERE entity_type = :entityType AND entity_id = :entityId")
    suspend fun getMemberships(entityType: String, entityId: String): List<MembershipEntity>

    @Query("SELECT * FROM memberships")
    suspend fun getAllMemberships(): List<MembershipEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMemberships(items: List<MembershipEntity>)

    @Query("DELETE FROM memberships")
    suspend fun clearMemberships()

    @Query("DELETE FROM memberships WHERE entity_type = :entityType AND entity_id = :entityId AND user_id = :userId")
    suspend fun deleteMembership(entityType: String, entityId: String, userId: String)

    @Query("SELECT * FROM invites WHERE bucket = :bucket ORDER BY created_at DESC")
    fun observeInvites(bucket: String): Flow<List<InviteEntity>>

    @Query("SELECT * FROM invites WHERE bucket = :bucket AND id = :id LIMIT 1")
    suspend fun getInvite(bucket: String, id: String): InviteEntity?

    @Query("DELETE FROM invites WHERE bucket = :bucket")
    suspend fun clearInviteBucket(bucket: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertInvites(items: List<InviteEntity>)

    @Query("SELECT * FROM outbox ORDER BY id")
    suspend fun getAllOutbox(): List<OutboxEntity>

    @Query("SELECT * FROM outbox ORDER BY id LIMIT 1")
    suspend fun getFirstOutbox(): OutboxEntity?

    @Insert
    suspend fun insertOutbox(item: OutboxEntity): Long

    @Update
    suspend fun updateOutbox(item: OutboxEntity)

    @Query("DELETE FROM outbox WHERE id = :id")
    suspend fun deleteOutbox(id: Long)

    @Query("SELECT COUNT(*) FROM outbox WHERE entity_type = :entityType AND entity_id = :entityId")
    suspend fun countOutboxForEntity(entityType: String, entityId: String): Int

    @Query("SELECT COUNT(*) FROM outbox")
    fun observeOutboxCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM outbox")
    suspend fun pendingOutboxCount(): Int

    @Query("DELETE FROM outbox")
    suspend fun clearOutbox()

    @Query("DELETE FROM invites")
    suspend fun clearInvites()

    @Query("UPDATE recipes SET pending = 0 WHERE id = :id")
    suspend fun markRecipeSynced(id: String)

    @Query("UPDATE lists SET pending = 0 WHERE id = :id")
    suspend fun markListSynced(id: String)

    @Query("UPDATE list_items SET pending = 0 WHERE id = :id")
    suspend fun markListItemSynced(id: String)

    @Query("UPDATE base_baskets SET pending = 0 WHERE id = :id")
    suspend fun markBaseSynced(id: String)

    @Query("UPDATE base_items SET pending = 0 WHERE id = :id")
    suspend fun markBaseItemSynced(id: String)

    @Query("UPDATE plans SET pending = 0 WHERE id = :id")
    suspend fun markPlanSynced(id: String)

    @Query("UPDATE plan_entries SET pending = 0 WHERE id = :id")
    suspend fun markPlanEntrySynced(id: String)
}

package ru.kitchenflow.core.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        RecipeEntity::class,
        ListEntity::class,
        ListItemEntity::class,
        BaseBasketEntity::class,
        BaseItemEntity::class,
        PlanEntity::class,
        PlanEntryEntity::class,
        MembershipEntity::class,
        InviteEntity::class,
        OutboxEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class KitchenDatabase : RoomDatabase() {
    abstract fun localDao(): LocalDao
}

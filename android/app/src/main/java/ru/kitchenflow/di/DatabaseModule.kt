package ru.kitchenflow.di

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import ru.kitchenflow.core.data.local.KitchenDatabase
import ru.kitchenflow.core.data.local.LocalDao

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): KitchenDatabase =
        Room.databaseBuilder(context, KitchenDatabase::class.java, "kitchenflow.db")
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()

    @Provides
    @Singleton
    fun provideLocalDao(database: KitchenDatabase): LocalDao = database.localDao()
}

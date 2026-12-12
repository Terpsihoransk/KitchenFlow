package ru.kitchenflow.core.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.activeListDataStore by preferencesDataStore(name = "active_list")

/**
 * Локальный выбор активного списка покупок. Ключ — uid: у разных аккаунтов
 * на устройстве свои активные списки. Значение переживает перезапуск
 * и не зависит от `updatedAt` документов в Firestore.
 */
@Singleton
class ActiveListStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    suspend fun get(uid: String): String? = preferences(uid).first()

    suspend fun set(uid: String, listId: String?) {
        try {
            context.activeListDataStore.edit { prefs ->
                if (listId == null) {
                    prefs.remove(key(uid))
                } else {
                    prefs[key(uid)] = listId
                }
            }
        } catch (_: IOException) {
            // Выбор не сохранился — в следующий раз список определится заново.
        }
    }

    fun observe(uid: String): Flow<String?> = preferences(uid)

    private fun preferences(uid: String): Flow<String?> = context.activeListDataStore.data
        .catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map { prefs -> prefs[key(uid)] }

    private fun key(uid: String) = stringPreferencesKey("active_list_$uid")
}

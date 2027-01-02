package ru.kitchenflow.core.data.session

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
import kotlinx.serialization.json.Json

private val Context.authSessionDataStore by preferencesDataStore(name = "auth_session")

interface SessionStore {
    val session: Flow<Session?>
    suspend fun read(): Session?
    suspend fun save(session: Session)
    suspend fun clear()
}

@Singleton
class DataStoreSessionStore @Inject constructor(
    @ApplicationContext private val context: Context,
    private val cipher: TokenCipher,
    private val json: Json,
) : SessionStore {

    override val session: Flow<Session?> = context.authSessionDataStore.data
        .catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map { prefs -> prefs[KEY]?.let(::decode) }

    override suspend fun read(): Session? {
        val prefs = try {
            context.authSessionDataStore.data.first()
        } catch (_: IOException) {
            return null
        }
        return prefs[KEY]?.let(::decode)
    }

    override suspend fun save(session: Session) {
        val payload = json.encodeToString(Session.serializer(), session)
        val encrypted = cipher.encrypt(payload)
        context.authSessionDataStore.edit { prefs -> prefs[KEY] = encrypted }
    }

    override suspend fun clear() {
        context.authSessionDataStore.edit { prefs -> prefs.remove(KEY) }
    }

    private fun decode(encrypted: String): Session? = runCatching {
        val payload = cipher.decrypt(encrypted)
        json.decodeFromString(Session.serializer(), payload)
    }.getOrNull()

    private companion object {
        val KEY = stringPreferencesKey("encrypted_session")
    }
}

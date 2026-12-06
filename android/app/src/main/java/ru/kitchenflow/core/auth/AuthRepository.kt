package ru.kitchenflow.core.auth

import android.app.Activity
import kotlinx.coroutines.flow.Flow

interface AuthRepository {
    val account: Flow<Account?>
    val isConfigured: Boolean

    suspend fun signInWithGoogle(activity: Activity): AuthResult
    suspend fun signInAnonymously(): AuthResult
    fun signOut()
}

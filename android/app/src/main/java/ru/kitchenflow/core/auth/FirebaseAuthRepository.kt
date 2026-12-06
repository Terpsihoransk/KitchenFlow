package ru.kitchenflow.core.auth

import android.app.Activity
import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.tasks.await
import ru.kitchenflow.BuildConfig

@Singleton
class FirebaseAuthRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) : AuthRepository {

    private val firebaseAuth: FirebaseAuth? by lazy {
        runCatching {
            if (FirebaseApp.getApps(context).isNotEmpty()) FirebaseAuth.getInstance() else null
        }.getOrNull()
    }

    override val isConfigured: Boolean
        get() = firebaseAuth != null && BuildConfig.WEB_CLIENT_ID.isNotBlank()

    override val account: Flow<Account?> = callbackFlow {
        val auth = firebaseAuth
        if (auth == null) {
            trySend(null)
            awaitClose { }
            return@callbackFlow
        }

        val listener = FirebaseAuth.AuthStateListener { state ->
            trySend(state.currentUser?.toAccount())
        }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }.distinctUntilChanged()

    override suspend fun signInWithGoogle(activity: Activity): AuthResult {
        val auth = firebaseAuth ?: return AuthResult.Error(FIREBASE_SETUP_MESSAGE)
        if (BuildConfig.WEB_CLIENT_ID.isBlank()) {
            return AuthResult.Error(WEB_CLIENT_MESSAGE)
        }

        return try {
            val option = GetGoogleIdOption.Builder()
                .setServerClientId(BuildConfig.WEB_CLIENT_ID)
                .setFilterByAuthorizedAccounts(false)
                .setAutoSelectEnabled(false)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(option)
                .build()
            val response = CredentialManager.create(activity).getCredential(activity, request)
            val googleId = GoogleIdTokenCredential.createFrom(response.credential.data)
            val firebaseCredential = GoogleAuthProvider.getCredential(googleId.idToken, null)
            val user = auth.signInWithCredential(firebaseCredential).await().user
                ?: return AuthResult.Error("Google вернул пустой профиль")
            AuthResult.Success(user.toAccount())
        } catch (e: GetCredentialException) {
            AuthResult.Error(e.message ?: "Не удалось открыть выбор Google-аккаунта")
        } catch (e: Exception) {
            AuthResult.Error(e.message ?: "Не удалось войти")
        }
    }

    override suspend fun signInAnonymously(): AuthResult {
        val auth = firebaseAuth ?: return AuthResult.Error(FIREBASE_SETUP_MESSAGE)
        return try {
            val user = auth.signInAnonymously().await().user
                ?: return AuthResult.Error("Firebase вернул пустой профиль")
            AuthResult.Success(user.toAccount())
        } catch (e: Exception) {
            AuthResult.Error(e.message ?: "Не удалось войти без аккаунта")
        }
    }

    override fun signOut() {
        firebaseAuth?.signOut()
    }

    private fun FirebaseUser.toAccount() = Account(
        uid = uid,
        email = email,
        displayName = displayName,
        photoUrl = photoUrl?.toString(),
        isAnonymous = isAnonymous,
    )

    private companion object {
        const val FIREBASE_SETUP_MESSAGE =
            "Firebase не настроен. Добавьте google-services.json и Web Client ID."
        const val WEB_CLIENT_MESSAGE =
            "Не задан Web Client ID. Укажите KITCHENFLOW_WEB_CLIENT_ID в gradle.properties."
    }
}

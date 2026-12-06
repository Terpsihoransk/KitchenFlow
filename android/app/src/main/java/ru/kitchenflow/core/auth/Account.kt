package ru.kitchenflow.core.auth

data class Account(
    val uid: String,
    val email: String?,
    val displayName: String?,
    val photoUrl: String?,
    val isAnonymous: Boolean,
)

sealed interface AuthResult {
    data class Success(val account: Account) : AuthResult
    data class Error(val message: String) : AuthResult
}

package ru.kitchenflow.core.domain

import java.time.Instant

enum class ShareEntityType {
    LIST,
    BASE,
    PLAN,
    RECIPE,
}

enum class ShareRole(val title: String) {
    OWNER("Владелец"),
    EDITOR("Семья"),
    VIEWER("Друзья"),
}

data class Member(
    val uid: String,
    val email: String? = null,
    val displayName: String? = null,
    val role: ShareRole = ShareRole.VIEWER,
    val isCurrentUser: Boolean = false,
)

data class PendingInvite(
    val id: String,
    val entityType: ShareEntityType,
    val entityId: String,
    val fromName: String?,
    val fromEmail: String?,
    val role: ShareRole,
    val createdAt: Instant?,
)

data class SentInvite(
    val id: String,
    val toEmail: String,
    val role: ShareRole,
    val entityType: ShareEntityType,
    val status: String,
    val createdAt: Instant?,
)

private val EMAIL_PATTERN = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")

fun String.looksLikeEmail(): Boolean = EMAIL_PATTERN.matches(trim().lowercase())

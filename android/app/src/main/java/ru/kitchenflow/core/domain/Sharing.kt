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

/**
 * Схлопывает участников с одинаковым uid в одну запись, сохраняя имя, email и старшую роль.
 * Нужна и при чтении документа, и на экране: повтор uid не должен давать дубли ключей в LazyColumn.
 */
fun List<Member>.deduplicateByUid(): List<Member> {
    if (size <= 1) return this
    val merged = LinkedHashMap<String, Member>(size)
    forEach { member ->
        merged[member.uid] = merged[member.uid]?.mergedWith(member) ?: member
    }
    return merged.values.toList()
}

private fun Member.mergedWith(other: Member): Member = copy(
    email = email?.takeIf { it.isNotBlank() } ?: other.email?.takeIf { it.isNotBlank() },
    displayName = displayName?.takeIf { it.isNotBlank() }
        ?: other.displayName?.takeIf { it.isNotBlank() },
    role = if (role.privilege() >= other.role.privilege()) role else other.role,
    isCurrentUser = isCurrentUser || other.isCurrentUser,
)

private fun ShareRole.privilege(): Int = when (this) {
    ShareRole.OWNER -> 2
    ShareRole.EDITOR -> 1
    ShareRole.VIEWER -> 0
}

private val EMAIL_PATTERN = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")

fun String.looksLikeEmail(): Boolean = EMAIL_PATTERN.matches(trim().lowercase())


fun ShareEntityType.toApiValue(): String = when (this) {
    ShareEntityType.RECIPE -> "recipe"
    ShareEntityType.LIST -> "list"
    ShareEntityType.BASE -> "base"
    ShareEntityType.PLAN -> "plan"
}

fun apiShareEntityType(value: String): ShareEntityType = when (value.lowercase()) {
    "recipe" -> ShareEntityType.RECIPE
    "list" -> ShareEntityType.LIST
    "base" -> ShareEntityType.BASE
    "plan" -> ShareEntityType.PLAN
    else -> ShareEntityType.LIST
}

fun ShareRole.toApiRole(): String = when (this) {
    ShareRole.OWNER -> "owner"
    ShareRole.EDITOR -> "editor"
    ShareRole.VIEWER -> "reader"
}

fun apiShareRole(value: String): ShareRole = when (value.lowercase()) {
    "owner" -> ShareRole.OWNER
    "editor" -> ShareRole.EDITOR
    else -> ShareRole.VIEWER
}

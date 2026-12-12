package ru.kitchenflow.core.domain

enum class ShareEntityType {
    LIST,
    BASE,
    PLAN,
}

enum class ShareRole(val title: String) {
    OWNER("Владелец"),
    EDITOR("Редактор"),
    VIEWER("Читатель"),
}

data class Member(
    val uid: String,
    val email: String? = null,
    val displayName: String? = null,
    val role: ShareRole = ShareRole.VIEWER,
    val isCurrentUser: Boolean = false,
)

private val EMAIL_PATTERN = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")

fun String.looksLikeEmail(): Boolean = EMAIL_PATTERN.matches(trim().lowercase())

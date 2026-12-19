package ru.kitchenflow.core.data.firestore

import ru.kitchenflow.core.domain.Member
import ru.kitchenflow.core.domain.ShareRole
import ru.kitchenflow.core.domain.deduplicateByUid

internal fun mapMemberList(
    data: Map<String, Any?>?,
    currentUid: String,
    currentEmail: String?,
): List<Member> {
    if (data == null) return emptyList()
    val ownerUid = data["ownerUid"] as? String
    val memberUids = (data["memberUids"] as? List<*>)
        ?.filterIsInstance<String>()
        .orEmpty()
        .distinct()
    val roles = (data["roles"] as? Map<*, *>)
        ?.entries
        ?.associate { it.key.toString() to it.value.toString() }
        .orEmpty()
    val profiles = (data["memberProfiles"] as? Map<*, *>)
        ?.entries
        ?.associate { entry ->
            entry.key.toString() to (entry.value as? Map<*, *>)
                ?.entries
                ?.associate { it.key.toString() to it.value }
                .orEmpty()
        }
        .orEmpty()

    return memberUids.map { uid ->
        val profile = profiles[uid].orEmpty()
        val role = roles[uid]
            ?.let { runCatching { ShareRole.valueOf(it.uppercase()) }.getOrNull() }
            ?: if (uid == ownerUid) ShareRole.OWNER else ShareRole.VIEWER
        Member(
            uid = uid,
            email = profile["email"] as? String
                ?: if (uid == currentUid) currentEmail else null,
            displayName = if (uid == currentUid) {
                "Вы"
            } else {
                profile["displayName"] as? String
            },
            role = role,
            isCurrentUser = uid == currentUid,
        )
    }
        .deduplicateByUid()
        .sortedWith(
            compareBy(
                { it.role != ShareRole.OWNER },
                { it.displayName ?: it.email ?: it.uid },
            ),
        )
}

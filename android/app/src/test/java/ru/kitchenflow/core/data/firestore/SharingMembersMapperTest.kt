package ru.kitchenflow.core.data.firestore

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.kitchenflow.core.domain.ShareRole

class SharingMembersMapperTest {
    @Test
    fun `duplicate member uids return unique members`() {
        val data = mapOf(
            "ownerUid" to "owner-uid",
            "memberUids" to listOf("owner-uid", "friend-uid", "friend-uid"),
            "roles" to mapOf("owner-uid" to "owner", "friend-uid" to "editor"),
            "memberProfiles" to mapOf(
                "friend-uid" to mapOf(
                    "email" to "friend@example.com",
                    "displayName" to "Максим",
                ),
            ),
        )

        val members = mapMemberList(data, "owner-uid", "owner@example.com")

        assertEquals(2, members.size)
        assertEquals(listOf("owner-uid", "friend-uid"), members.map { it.uid })
        val friend = members.first { it.uid == "friend-uid" }
        assertEquals("friend@example.com", friend.email)
        assertEquals("Максим", friend.displayName)
        assertEquals(ShareRole.EDITOR, friend.role)
    }

    @Test
    fun `current user gets email fallback and own label`() {
        val data = mapOf(
            "ownerUid" to "owner-uid",
            "memberUids" to listOf("owner-uid"),
            "roles" to mapOf("owner-uid" to "owner"),
            "memberProfiles" to emptyMap<String, Any>(),
        )

        val members = mapMemberList(data, "owner-uid", "owner@example.com")

        assertEquals(1, members.size)
        val owner = members.single()
        assertEquals("owner@example.com", owner.email)
        assertEquals("Вы", owner.displayName)
        assertTrue(owner.isCurrentUser)
        assertEquals(ShareRole.OWNER, owner.role)
    }

    @Test
    fun `null document maps to empty list`() {
        assertTrue(mapMemberList(null, "owner-uid", null).isEmpty())
    }
}

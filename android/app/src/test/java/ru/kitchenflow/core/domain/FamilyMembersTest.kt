package ru.kitchenflow.core.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FamilyMembersTest {
    @Test
    fun `members with the same uid collapse into one`() {
        val members = listOf(
            Member(
                uid = "friend-uid",
                email = "old@example.com",
                displayName = "Максим",
                role = ShareRole.VIEWER,
            ),
            Member(
                uid = "friend-uid",
                email = "new@example.com",
                role = ShareRole.EDITOR,
                isCurrentUser = true,
            ),
            Member(
                uid = "other-uid",
                email = "other@example.com",
                displayName = "Оля",
                role = ShareRole.OWNER,
            ),
        )

        val unique = members.deduplicateByUid()

        assertEquals(listOf("friend-uid", "other-uid"), unique.map { it.uid })
        val friend = unique.first { it.uid == "friend-uid" }
        assertEquals("old@example.com", friend.email)
        assertEquals("Максим", friend.displayName)
        assertEquals(ShareRole.EDITOR, friend.role)
        assertTrue(friend.isCurrentUser)
    }

    @Test
    fun `members with the same uid and blank email collapse into one`() {
        val members = listOf(
            Member(uid = "friend-uid", email = " ", displayName = "Максим"),
            Member(uid = "friend-uid", email = null, displayName = null, role = ShareRole.VIEWER),
        )

        val unique = members.deduplicateByUid()

        assertEquals(1, unique.size)
        assertEquals("Максим", unique.single().displayName)
        assertNull(unique.single().email)
    }

    @Test
    fun `unique members keep their data untouched`() {
        val members = listOf(
            Member(uid = "owner", email = "owner@example.com", displayName = "Вы", role = ShareRole.OWNER),
            Member(uid = "friend", email = "friend@example.com", displayName = "Максим", role = ShareRole.EDITOR),
        )

        assertEquals(members, members.deduplicateByUid())
    }
}

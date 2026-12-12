package ru.kitchenflow.core.data.demo

import java.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.kitchenflow.core.domain.PendingInvite
import ru.kitchenflow.core.domain.SentInvite
import ru.kitchenflow.core.domain.ShareEntityType
import ru.kitchenflow.core.domain.ShareRole

class DemoSharingRepositoryTest {
    @Test
    fun `demo family has an owner and an editor`() = runBlocking {
        val repository = DemoSharingRepository()
        val members = repository.observeMembers(ShareEntityType.LIST, null).first()

        assertEquals(2, members.size)
        assertEquals(ShareRole.OWNER, members.first().role)
        assertTrue(members.any { it.role == ShareRole.EDITOR })
    }

    @Test
    fun `inviting a new email adds a viewer`() = runBlocking {
        val repository = DemoSharingRepository()

        assertTrue(
            repository.invite(ShareEntityType.LIST, null, "olga@example.com", ShareRole.VIEWER).isSuccess,
        )
        val members = repository.observeMembers(ShareEntityType.LIST, null).first()

        val added = members.first { it.email == "olga@example.com" }
        assertEquals(ShareRole.VIEWER, added.role)
    }

    @Test
    fun `inviting an existing email updates the role`() = runBlocking {
        val repository = DemoSharingRepository()

        assertTrue(
            repository.invite(ShareEntityType.LIST, null, "maxim@example.com", ShareRole.VIEWER).isSuccess,
        )
        val members = repository.observeMembers(ShareEntityType.LIST, null).first()

        assertEquals(1, members.count { it.email == "maxim@example.com" })
        assertEquals(
            ShareRole.VIEWER,
            members.first { it.email == "maxim@example.com" }.role,
        )
    }

    @Test
    fun `invite rejects an empty email and the owner role`() = runBlocking {
        val repository = DemoSharingRepository()

        assertTrue(repository.invite(ShareEntityType.LIST, null, "  ", ShareRole.VIEWER).isFailure)
        assertTrue(repository.invite(ShareEntityType.LIST, null, "maxim@", ShareRole.VIEWER).isFailure)
        assertTrue(
            repository.invite(ShareEntityType.LIST, null, "olga@example.com", ShareRole.OWNER).isFailure,
        )
    }

    @Test
    fun `base basket starts with its own owner and editor`() = runBlocking {
        val repository = DemoSharingRepository()
        val members = repository.observeMembers(ShareEntityType.BASE, null).first()

        assertEquals(2, members.size)
        assertEquals(ShareRole.OWNER, members.first().role)
        assertTrue(members.any { it.role == ShareRole.EDITOR })
    }

    @Test
    fun `inviting to the base basket does not change the list`() = runBlocking {
        val repository = DemoSharingRepository()

        assertTrue(
            repository.invite(ShareEntityType.BASE, null, "olga@example.com", ShareRole.VIEWER).isSuccess,
        )
        val baseMembers = repository.observeMembers(ShareEntityType.BASE, null).first()
        val listMembers = repository.observeMembers(ShareEntityType.LIST, null).first()

        assertEquals(3, baseMembers.size)
        assertEquals(
            ShareRole.VIEWER,
            baseMembers.first { it.email == "olga@example.com" }.role,
        )
        assertEquals(2, listMembers.size)
        assertTrue(listMembers.none { it.email == "olga@example.com" })
    }

    @Test
    fun `recipe members are stored apart from the shopping list`() = runBlocking {
        val repository = DemoSharingRepository()

        assertTrue(
            repository.invite(
                ShareEntityType.RECIPE,
                "recipe_1",
                "olga@example.com",
                ShareRole.VIEWER,
            ).isSuccess,
        )
        val recipeMembers = repository.observeMembers(ShareEntityType.RECIPE, "recipe_1").first()
        val listMembers = repository.observeMembers(ShareEntityType.LIST, null).first()

        assertEquals(3, recipeMembers.size)
        assertEquals(
            ShareRole.VIEWER,
            recipeMembers.first { it.email == "olga@example.com" }.role,
        )
        assertEquals(2, listMembers.size)
        assertTrue(listMembers.none { it.email == "olga@example.com" })
    }

    @Test
    fun `recipe starts with its own owner and editor`() = runBlocking {
        val repository = DemoSharingRepository()
        val members = repository.observeMembers(ShareEntityType.RECIPE, "recipe_1").first()

        assertEquals(2, members.size)
        assertEquals(ShareRole.OWNER, members.first().role)
        assertTrue(members.any { it.role == ShareRole.EDITOR })
    }

    @Test
    fun `editor can leave the shared recipe`() = runBlocking {
        val repository = DemoSharingRepository(emptyList(), "demo-editor")

        assertTrue(repository.leave(ShareEntityType.RECIPE).isSuccess)

        val members = repository.observeMembers(ShareEntityType.RECIPE, "recipe_1").first()
        assertEquals(1, members.size)
        assertEquals(ShareRole.OWNER, members.first().role)
    }

    @Test
    fun `share roles are named family and friends`() {
        assertEquals("Владелец", ShareRole.OWNER.title)
        assertEquals("Семья", ShareRole.EDITOR.title)
        assertEquals("Друзья", ShareRole.VIEWER.title)
    }

    @Test
    fun `pending invites start empty in demo mode`() = runBlocking {
        val repository = DemoSharingRepository()

        assertTrue(repository.observePendingInvites().first().isEmpty())
    }

    @Test
    fun `accepting an invite removes it from the pending list`() = runBlocking {
        val invite = sampleInvite()
        val repository = DemoSharingRepository(listOf(invite))

        assertTrue(repository.acceptInvite(invite.id).isSuccess)

        assertTrue(repository.observePendingInvites().first().isEmpty())
        assertEquals(2, repository.observeMembers(ShareEntityType.LIST, null).first().size)
    }

    @Test
    fun `declining an invite removes it and adds no members`() = runBlocking {
        val invite = sampleInvite()
        val repository = DemoSharingRepository(listOf(invite))

        assertTrue(repository.declineInvite(invite.id).isSuccess)

        assertTrue(repository.observePendingInvites().first().isEmpty())
        assertEquals(2, repository.observeMembers(ShareEntityType.LIST, null).first().size)
    }

    @Test
    fun `owner removes an editor from the list`() = runBlocking {
        val repository = DemoSharingRepository()
        val editor = repository.observeMembers(ShareEntityType.LIST, null).first()
            .first { it.role == ShareRole.EDITOR }

        assertTrue(repository.removeMember(ShareEntityType.LIST, "demo_list", editor.uid).isSuccess)

        val members = repository.observeMembers(ShareEntityType.LIST, null).first()
        assertEquals(1, members.size)
        assertTrue(members.none { it.uid == editor.uid })
    }

    @Test
    fun `owner cannot be removed`() = runBlocking {
        val repository = DemoSharingRepository()
        val owner = repository.observeMembers(ShareEntityType.LIST, null).first()
            .first { it.role == ShareRole.OWNER }

        assertTrue(repository.removeMember(ShareEntityType.LIST, "demo_list", owner.uid).isFailure)
        assertEquals(2, repository.observeMembers(ShareEntityType.LIST, null).first().size)
    }

    @Test
    fun `editor cannot remove another member`() = runBlocking {
        val repository = DemoSharingRepository(emptyList(), "demo-editor")
        assertTrue(
            repository.invite(ShareEntityType.LIST, null, "olga@example.com", ShareRole.VIEWER).isSuccess,
        )
        val viewer = repository.observeMembers(ShareEntityType.LIST, null).first()
            .first { it.email == "olga@example.com" }

        assertTrue(repository.removeMember(ShareEntityType.LIST, "demo_list", viewer.uid).isFailure)
        assertEquals(3, repository.observeMembers(ShareEntityType.LIST, null).first().size)
    }

    @Test
    fun `editor can leave the shared list`() = runBlocking {
        val repository = DemoSharingRepository(emptyList(), "demo-editor")

        assertTrue(repository.leave(ShareEntityType.LIST).isSuccess)

        val members = repository.observeMembers(ShareEntityType.LIST, null).first()
        assertEquals(1, members.size)
        assertEquals(ShareRole.OWNER, members.first().role)
    }

    @Test
    fun `owner cannot leave the shared list`() = runBlocking {
        val repository = DemoSharingRepository()

        assertTrue(repository.leave(ShareEntityType.LIST).isFailure)
        assertEquals(2, repository.observeMembers(ShareEntityType.LIST, null).first().size)
    }

    @Test
    fun `sent invites start empty in demo mode`() = runBlocking {
        val repository = DemoSharingRepository()

        assertTrue(repository.observeSentInvites().first().isEmpty())
    }

    @Test
    fun `sent invites expose the seeded invites`() = runBlocking {
        val older = sampleSentInvite(id = "sent_older", toEmail = "olga@example.com")
        val newer = sampleSentInvite(
            id = "sent_newer",
            toEmail = "pavel@example.com",
            createdAt = Instant.parse("2026-12-12T12:00:00Z"),
        )
        val repository = DemoSharingRepository(
            initialInvites = emptyList(),
            currentUid = "demo-owner",
            initialSentInvites = listOf(newer, older),
        )

        val sent = repository.observeSentInvites().first()

        assertEquals(listOf("sent_newer", "sent_older"), sent.map { it.id })
        assertEquals("pavel@example.com", sent.first().toEmail)
        assertEquals(ShareRole.EDITOR, sent.first().role)
    }

    @Test
    fun `cancelling a sent invite removes it from the list`() = runBlocking {
        val invite = sampleSentInvite()
        val repository = DemoSharingRepository(
            initialInvites = emptyList(),
            currentUid = "demo-owner",
            initialSentInvites = listOf(invite),
        )

        assertTrue(repository.cancelInvite(invite.id).isSuccess)

        assertTrue(repository.observeSentInvites().first().isEmpty())
    }

    @Test
    fun `cancelling an unknown invite fails`() = runBlocking {
        val repository = DemoSharingRepository()

        assertTrue(repository.cancelInvite("missing").isFailure)
    }

    private fun sampleSentInvite(
        id: String = "LIST_list_demo_olga@example.com",
        toEmail: String = "olga@example.com",
        createdAt: Instant = Instant.parse("2026-12-12T09:00:00Z"),
    ) = SentInvite(
        id = id,
        toEmail = toEmail,
        role = ShareRole.EDITOR,
        entityType = ShareEntityType.LIST,
        status = "PENDING",
        createdAt = createdAt,
    )

    private fun sampleInvite() = PendingInvite(
        id = "LIST_list_demo_olga@example.com",
        entityType = ShareEntityType.LIST,
        entityId = "list_demo",
        fromName = "Максим",
        fromEmail = "maxim@example.com",
        role = ShareRole.EDITOR,
        createdAt = Instant.parse("2026-12-12T10:00:00Z"),
    )
}

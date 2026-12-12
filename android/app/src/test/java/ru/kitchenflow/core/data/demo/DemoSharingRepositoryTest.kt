package ru.kitchenflow.core.data.demo

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.kitchenflow.core.domain.ShareEntityType
import ru.kitchenflow.core.domain.ShareRole

class DemoSharingRepositoryTest {
    @Test
    fun `demo family has an owner and an editor`() = runBlocking {
        val repository = DemoSharingRepository()
        val members = repository.observeMembers(ShareEntityType.LIST).first()

        assertEquals(2, members.size)
        assertEquals(ShareRole.OWNER, members.first().role)
        assertTrue(members.any { it.role == ShareRole.EDITOR })
    }

    @Test
    fun `inviting a new email adds a viewer`() = runBlocking {
        val repository = DemoSharingRepository()

        assertTrue(
            repository.invite(ShareEntityType.LIST, "olga@example.com", ShareRole.VIEWER).isSuccess,
        )
        val members = repository.observeMembers(ShareEntityType.LIST).first()

        val added = members.first { it.email == "olga@example.com" }
        assertEquals(ShareRole.VIEWER, added.role)
    }

    @Test
    fun `inviting an existing email updates the role`() = runBlocking {
        val repository = DemoSharingRepository()

        assertTrue(
            repository.invite(ShareEntityType.LIST, "maxim@example.com", ShareRole.VIEWER).isSuccess,
        )
        val members = repository.observeMembers(ShareEntityType.LIST).first()

        assertEquals(1, members.count { it.email == "maxim@example.com" })
        assertEquals(
            ShareRole.VIEWER,
            members.first { it.email == "maxim@example.com" }.role,
        )
    }

    @Test
    fun `invite rejects an empty email and the owner role`() = runBlocking {
        val repository = DemoSharingRepository()

        assertTrue(repository.invite(ShareEntityType.LIST, "  ", ShareRole.VIEWER).isFailure)
        assertTrue(repository.invite(ShareEntityType.LIST, "maxim@", ShareRole.VIEWER).isFailure)
        assertTrue(
            repository.invite(ShareEntityType.LIST, "olga@example.com", ShareRole.OWNER).isFailure,
        )
    }

    @Test
    fun `accepting invites is a no-op in demo mode`() = runBlocking {
        val repository = DemoSharingRepository()

        assertEquals(0, repository.acceptPendingInvites().getOrThrow())
    }
}

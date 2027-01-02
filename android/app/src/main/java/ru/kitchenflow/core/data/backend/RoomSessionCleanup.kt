package ru.kitchenflow.core.data.backend

import javax.inject.Inject
import javax.inject.Singleton
import ru.kitchenflow.core.data.local.LocalDao
import ru.kitchenflow.core.data.session.SessionCleanup

@Singleton
class RoomSessionCleanup @Inject constructor(
    private val dao: LocalDao,
) : SessionCleanup {
    override suspend fun clearLocalUserData() {
        dao.clearRecipes()
        dao.clearLists()
        dao.clearListItems()
        dao.clearBaseBaskets()
        dao.clearBaseItems()
        dao.clearPlans()
        dao.clearPlanEntries()
        dao.clearMemberships()
        dao.clearInvites()
        dao.clearOutbox()
    }
}

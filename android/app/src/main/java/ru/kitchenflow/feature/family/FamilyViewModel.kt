package ru.kitchenflow.feature.family

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ru.kitchenflow.core.data.SharingRepository
import ru.kitchenflow.core.data.sync.SyncManager
import ru.kitchenflow.core.domain.Member
import ru.kitchenflow.core.domain.PendingInvite
import ru.kitchenflow.core.domain.SentInvite
import ru.kitchenflow.core.domain.ShareEntityType
import ru.kitchenflow.core.domain.ShareRole
import ru.kitchenflow.core.domain.deduplicateByUid
import ru.kitchenflow.core.domain.looksLikeEmail

@HiltViewModel
class FamilyViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val sharingRepository: SharingRepository,
    private val syncManager: SyncManager,
) : ViewModel() {

    init {
        syncManager.requestSync()
        syncManager.requestFlush()
    }

    /** Сущность, к которой пришли из кнопки «Поделиться». По умолчанию — активный список. */
    val entityType: ShareEntityType = savedStateHandle.get<String>(ARG_ENTITY_TYPE)
        ?.takeIf { it.isNotBlank() }
        ?.let { value -> runCatching { ShareEntityType.valueOf(value) }.getOrNull() }
        ?: ShareEntityType.LIST

    val entityId: String? = savedStateHandle.get<String>(ARG_ENTITY_ID)
        ?.takeIf { it.isNotBlank() }

    val members: StateFlow<List<Member>> = sharingRepository
        .observeMembers(entityType, entityId)
        .map { it.deduplicateByUid() }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    val pendingInvites: StateFlow<List<PendingInvite>> = sharingRepository
        .observePendingInvites()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    val sentInvites: StateFlow<List<SentInvite>> = sharingRepository
        .observeSentInvites()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    val awaiting: StateFlow<Boolean> = sharingRepository
        .observeAwaiting(entityType, entityId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = false,
        )

    private val _events = Channel<String>(Channel.BUFFERED)
    val events: Flow<String> = _events.receiveAsFlow()

    fun invite(email: String, role: ShareRole) {
        val normalized = email.trim().lowercase()
        if (!normalized.looksLikeEmail()) {
            viewModelScope.launch { _events.send("Укажите email") }
            return
        }
        viewModelScope.launch {
            sharingRepository.invite(entityType, entityId, normalized, role).fold(
                onSuccess = { _events.send("Приглашение отправлено") },
                onFailure = { error ->
                    _events.send(error.message ?: "Не удалось отправить приглашение")
                },
            )
        }
    }

    fun acceptInvite(inviteId: String) {
        viewModelScope.launch {
            sharingRepository.acceptInvite(inviteId)
                .onSuccess { _events.send("Приглашение принято") }
                .onFailure { error ->
                    _events.send(error.message ?: "Не удалось принять приглашение")
                }
        }
    }

    fun changeRole(member: Member, role: ShareRole) {
        viewModelScope.launch {
            val targetId = entityId ?: sharingRepository.currentEntityId(entityType)
            if (targetId == null) {
                _events.send(missingEntityMessage(entityType))
                return@launch
            }
            sharingRepository.changeMemberRole(entityType, targetId, member.uid, role)
                .onSuccess { _events.send("Роль изменена") }
                .onFailure { error ->
                    _events.send(error.message ?: "Не удалось изменить роль")
                }
        }
    }

    fun removeMember(member: Member) {
        viewModelScope.launch {
            val targetId = entityId ?: sharingRepository.currentEntityId(entityType)
            if (targetId == null) {
                _events.send(missingEntityMessage(entityType))
                return@launch
            }
            sharingRepository.removeMember(entityType, targetId, member.uid)
                .onSuccess { _events.send("Участник удалён") }
                .onFailure { error ->
                    _events.send(error.message ?: "Не удалось удалить участника")
                }
        }
    }

    fun leave() {
        viewModelScope.launch {
            sharingRepository.leave(entityType)
                .onSuccess { _events.send(leaveMessage(entityType)) }
                .onFailure { error ->
                    _events.send(error.message ?: "Не удалось выйти")
                }
        }
    }

    private fun missingEntityMessage(entityType: ShareEntityType): String = when (entityType) {
        ShareEntityType.LIST -> "Сначала создайте список"
        ShareEntityType.BASE -> "Сначала откройте «Базу»"
        ShareEntityType.PLAN -> "Сначала откройте «План»"
        ShareEntityType.RECIPE -> "Сначала откройте рецепт"
    }

    private fun leaveMessage(entityType: ShareEntityType): String = when (entityType) {
        ShareEntityType.LIST -> "Вы вышли из списка"
        ShareEntityType.BASE -> "Вы вышли из базы"
        ShareEntityType.PLAN -> "Вы вышли из плана"
        ShareEntityType.RECIPE -> "Вы вышли из рецепта"
    }

    fun declineInvite(inviteId: String) {
        viewModelScope.launch {
            sharingRepository.declineInvite(inviteId)
                .onSuccess { _events.send("Приглашение отклонено") }
                .onFailure { error ->
                    _events.send(error.message ?: "Не удалось отклонить приглашение")
                }
        }
    }

    fun cancelInvite(inviteId: String) {
        viewModelScope.launch {
            sharingRepository.cancelInvite(inviteId)
                .onSuccess { _events.send("Приглашение отменено") }
                .onFailure { error ->
                    _events.send(error.message ?: "Не удалось отменить приглашение")
                }
        }
    }

    private companion object {
        const val ARG_ENTITY_TYPE = "entityType"
        const val ARG_ENTITY_ID = "entityId"
    }
}

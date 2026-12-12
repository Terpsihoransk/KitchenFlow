package ru.kitchenflow.feature.family

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ru.kitchenflow.core.data.SharingRepository
import ru.kitchenflow.core.domain.Member
import ru.kitchenflow.core.domain.PendingInvite
import ru.kitchenflow.core.domain.SentInvite
import ru.kitchenflow.core.domain.ShareEntityType
import ru.kitchenflow.core.domain.ShareRole
import ru.kitchenflow.core.domain.looksLikeEmail

@HiltViewModel
class FamilyViewModel @Inject constructor(
    private val sharingRepository: SharingRepository,
) : ViewModel() {

    private val _selectedEntity = MutableStateFlow(ShareEntityType.LIST)
    val selectedEntity: StateFlow<ShareEntityType> = _selectedEntity.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val members: StateFlow<List<Member>> = selectedEntity
        .flatMapLatest { sharingRepository.observeMembers(it) }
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

    private val _events = Channel<String>(Channel.BUFFERED)
    val events: Flow<String> = _events.receiveAsFlow()

    fun selectEntity(type: ShareEntityType) {
        if (
            type == ShareEntityType.LIST ||
            type == ShareEntityType.BASE ||
            type == ShareEntityType.PLAN
        ) {
            _selectedEntity.value = type
        }
    }

    fun invite(email: String, role: ShareRole) {
        val normalized = email.trim().lowercase()
        if (!normalized.looksLikeEmail()) {
            viewModelScope.launch { _events.send("Укажите email") }
            return
        }
        viewModelScope.launch {
            sharingRepository.invite(selectedEntity.value, normalized, role).fold(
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

    fun removeMember(member: Member) {
        viewModelScope.launch {
            val entityType = selectedEntity.value
            val entityId = sharingRepository.currentEntityId(entityType)
            if (entityId == null) {
                _events.send(missingEntityMessage(entityType))
                return@launch
            }
            sharingRepository.removeMember(entityType, entityId, member.uid)
                .onSuccess { _events.send("Участник удалён") }
                .onFailure { error ->
                    _events.send(error.message ?: "Не удалось удалить участника")
                }
        }
    }

    fun leave() {
        viewModelScope.launch {
            val entityType = selectedEntity.value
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
    }

    private fun leaveMessage(entityType: ShareEntityType): String = when (entityType) {
        ShareEntityType.LIST -> "Вы вышли из списка"
        ShareEntityType.BASE -> "Вы вышли из базы"
        ShareEntityType.PLAN -> "Вы вышли из плана"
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
}

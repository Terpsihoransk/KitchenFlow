package ru.kitchenflow.feature.family

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ru.kitchenflow.core.data.SharingRepository
import ru.kitchenflow.core.domain.Member
import ru.kitchenflow.core.domain.PendingInvite
import ru.kitchenflow.core.domain.ShareEntityType
import ru.kitchenflow.core.domain.ShareRole
import ru.kitchenflow.core.domain.looksLikeEmail

@HiltViewModel
class FamilyViewModel @Inject constructor(
    private val sharingRepository: SharingRepository,
) : ViewModel() {

    val members: StateFlow<List<Member>> = sharingRepository
        .observeMembers(ShareEntityType.LIST)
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

    private val _events = Channel<String>(Channel.BUFFERED)
    val events: Flow<String> = _events.receiveAsFlow()

    fun invite(email: String, role: ShareRole) {
        val normalized = email.trim().lowercase()
        if (!normalized.looksLikeEmail()) {
            viewModelScope.launch { _events.send("Укажите email") }
            return
        }
        viewModelScope.launch {
            sharingRepository.invite(ShareEntityType.LIST, normalized, role).fold(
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
                .onSuccess { _events.send("Вы присоединились к общему списку") }
                .onFailure { error ->
                    _events.send(error.message ?: "Не удалось принять приглашение")
                }
        }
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
}

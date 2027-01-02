package ru.kitchenflow.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import ru.kitchenflow.core.auth.Account
import ru.kitchenflow.core.auth.AuthRepository
import ru.kitchenflow.core.data.SharingRepository
import ru.kitchenflow.core.data.sync.SyncManager
import ru.kitchenflow.core.data.sync.SyncStatus
import ru.kitchenflow.core.network.NetworkMonitor

@HiltViewModel
class MainViewModel @Inject constructor(
    networkMonitor: NetworkMonitor,
    authRepository: AuthRepository,
    sharingRepository: SharingRepository,
    private val syncManager: SyncManager,
) : ViewModel() {

    val isOnline: StateFlow<Boolean> = networkMonitor.isOnline.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = true,
    )

    val syncStatus: StateFlow<SyncStatus> = syncManager.status.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SyncStatus.SYNCED,
    )

    val account: StateFlow<Account?> = authRepository.account.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = null,
    )

    val pendingInviteCount: StateFlow<Int> = sharingRepository.observePendingInvites()
        .map { invites -> invites.size }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = 0,
        )

    suspend fun runForeground() {
        syncManager.runForeground()
    }

    fun requestSync() {
        syncManager.requestSync()
        syncManager.requestFlush()
    }
}

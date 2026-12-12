package ru.kitchenflow.core.data

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Сигнал «состав семьи изменился». Списки и участники переподписываются,
 * когда пользователь принял приглашение или его добавили в общую сущность.
 */
@Singleton
class MembershipSignal @Inject constructor() {
    private val version = MutableStateFlow(0)

    val changed: StateFlow<Int> = version.asStateFlow()

    fun notifyChanged() {
        version.update { it + 1 }
    }
}

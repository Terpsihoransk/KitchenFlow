package ru.kitchenflow.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import ru.kitchenflow.core.data.session.AndroidKeystoreTokenCipher
import ru.kitchenflow.core.data.session.DataStoreSessionStore
import ru.kitchenflow.core.data.session.SessionCleanup
import ru.kitchenflow.core.data.backend.RoomSessionCleanup
import ru.kitchenflow.core.data.session.SessionStore
import ru.kitchenflow.core.data.session.TokenCipher
import ru.kitchenflow.core.network.AuthApi
import ru.kitchenflow.core.network.BackendAuthApi

@Module
@InstallIn(SingletonComponent::class)
abstract class SessionModule {
    @Binds
    @Singleton
    abstract fun bindTokenCipher(impl: AndroidKeystoreTokenCipher): TokenCipher

    @Binds
    @Singleton
    abstract fun bindSessionStore(impl: DataStoreSessionStore): SessionStore

    @Binds
    @Singleton
    abstract fun bindAuthApi(impl: BackendAuthApi): AuthApi

    @Binds
    @Singleton
    abstract fun bindSessionCleanup(impl: RoomSessionCleanup): SessionCleanup
}

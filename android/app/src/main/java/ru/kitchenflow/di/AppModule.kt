package ru.kitchenflow.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import ru.kitchenflow.core.auth.AuthRepository
import ru.kitchenflow.core.auth.FirebaseAuthRepository
import ru.kitchenflow.core.data.BaseBasketRepository
import ru.kitchenflow.core.data.RecipeRepository
import ru.kitchenflow.core.data.RecipeRepositoryRouter
import ru.kitchenflow.core.data.ShoppingListRepository
import ru.kitchenflow.core.data.demo.DemoBaseBasketRepository
import ru.kitchenflow.core.data.demo.DemoShoppingListRepository

@Module
@InstallIn(SingletonComponent::class)
abstract class AppModule {
    @Binds
    @Singleton
    abstract fun bindAuthRepository(impl: FirebaseAuthRepository): AuthRepository

    @Binds
    @Singleton
    abstract fun bindRecipeRepository(impl: RecipeRepositoryRouter): RecipeRepository

    @Binds
    @Singleton
    abstract fun bindBaseBasketRepository(impl: DemoBaseBasketRepository): BaseBasketRepository

    @Binds
    @Singleton
    abstract fun bindShoppingListRepository(impl: DemoShoppingListRepository): ShoppingListRepository
}

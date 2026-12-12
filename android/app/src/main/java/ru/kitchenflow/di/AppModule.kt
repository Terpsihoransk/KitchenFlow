package ru.kitchenflow.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import ru.kitchenflow.core.auth.AuthRepository
import ru.kitchenflow.core.auth.FirebaseAuthRepository
import ru.kitchenflow.core.data.BaseBasketRepository
import ru.kitchenflow.core.data.BaseBasketRepositoryRouter
import ru.kitchenflow.core.data.PlanRepository
import ru.kitchenflow.core.data.RecipeRepository
import ru.kitchenflow.core.data.RecipeRepositoryRouter
import ru.kitchenflow.core.data.SharingRepository
import ru.kitchenflow.core.data.SharingRepositoryRouter
import ru.kitchenflow.core.data.ShoppingListRepository
import ru.kitchenflow.core.data.ShoppingListRepositoryRouter
import ru.kitchenflow.core.data.demo.DemoPlanRepository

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
    abstract fun bindBaseBasketRepository(impl: BaseBasketRepositoryRouter): BaseBasketRepository

    @Binds
    @Singleton
    abstract fun bindShoppingListRepository(impl: ShoppingListRepositoryRouter): ShoppingListRepository

    @Binds
    @Singleton
    abstract fun bindPlanRepository(impl: DemoPlanRepository): PlanRepository

    @Binds
    @Singleton
    abstract fun bindSharingRepository(impl: SharingRepositoryRouter): SharingRepository
}

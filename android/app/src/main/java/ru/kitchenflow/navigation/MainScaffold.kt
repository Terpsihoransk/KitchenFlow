package ru.kitchenflow.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Surface
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import kotlinx.coroutines.launch
import ru.kitchenflow.core.auth.Account
import ru.kitchenflow.core.designsystem.KfOfflineBanner
import ru.kitchenflow.core.designsystem.LocalKfPalette
import ru.kitchenflow.core.data.sync.SyncStatus
import ru.kitchenflow.core.domain.ShareEntityType
import ru.kitchenflow.feature.base.BaseScreen
import ru.kitchenflow.feature.family.FamilyScreen
import ru.kitchenflow.feature.list.ListScreen
import ru.kitchenflow.feature.plan.PlanScreen
import ru.kitchenflow.feature.recipes.RecipeDetailScreen
import ru.kitchenflow.feature.recipes.RecipeEditorScreen
import ru.kitchenflow.feature.recipes.RecipeEditorViewModel
import ru.kitchenflow.feature.recipes.RecipesScreen

@Composable
fun MainScaffold(
    account: Account?,
    isDemo: Boolean,
    onSignOut: () -> Unit,
    viewModel: MainViewModel = hiltViewModel(),
) {
    val palette = LocalKfPalette.current
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val syncStatus by viewModel.syncStatus.collectAsStateWithLifecycle()
    val pendingInviteCount by viewModel.pendingInviteCount.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner, isDemo) {
        if (!isDemo) {
            lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.runForeground()
            }
        }
    }
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val isFamilyRoute = currentRoute == Routes.FAMILY
    val showBottomBar = currentRoute == null ||
        TopDestination.entries.any { it.route == currentRoute } ||
        isFamilyRoute
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val onSoon: (String) -> Unit = { message ->
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message, duration = SnackbarDuration.Short)
        }
    }

    Scaffold(
        containerColor = palette.background,
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(horizontal = 8.dp),
            ) { data ->
                Snackbar(
                    snackbarData = data,
                    modifier = Modifier.padding(bottom = 72.dp),
                    shape = RoundedCornerShape(12.dp),
                    containerColor = palette.ink.copy(alpha = 0.92f),
                    contentColor = palette.surface,
                    actionColor = palette.accentSoft,
                )
            }
        },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = palette.surface,
                    tonalElevation = 0.dp,
                ) {
                    TopDestination.entries.forEach { destination ->
                        val selected = currentRoute == destination.route ||
                            (destination == TopDestination.FAMILY && isFamilyRoute)
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                val target = if (destination == TopDestination.FAMILY) {
                                    Routes.family()
                                } else {
                                    destination.route
                                }
                                navController.navigate(target) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    // Вкладка «Семья» всегда открывает активный список, а не
                                    // последнюю сущность, к которой пришли из «Поделиться».
                                    restoreState = destination != TopDestination.FAMILY
                                }
                            },
                            icon = {
                                BadgedBox(
                                    badge = {
                                        if (
                                            destination == TopDestination.FAMILY &&
                                            pendingInviteCount > 0
                                        ) {
                                            Badge(
                                                containerColor = palette.accent,
                                                contentColor = Color.White,
                                            ) {
                                                Text(pendingInviteCount.toString())
                                            }
                                        }
                                    },
                                ) {
                                    Icon(
                                        painter = painterResource(destination.icon),
                                        contentDescription = null,
                                        tint = if (selected) palette.accent else palette.muted2,
                                    )
                                }
                            },
                            label = {
                                Text(
                                    text = stringResource(destination.label),
                                    style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = palette.accent,
                                selectedTextColor = palette.accent,
                                indicatorColor = Color.Transparent,
                                unselectedIconColor = palette.muted2,
                                unselectedTextColor = palette.muted2,
                            ),
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            if (!isOnline) {
                KfOfflineBanner()
            } else if (!isDemo && syncStatus == SyncStatus.SAVING) {
                Surface(
                    color = palette.accentSoft,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Сохраняется…",
                        style = androidx.compose.material3.MaterialTheme.typography.labelMedium,
                        color = palette.accentPress,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp),
                    )
                }
            }
            NavHost(
                navController = navController,
                startDestination = TopDestination.LIST.route,
                modifier = Modifier.weight(1f),
            ) {
                composable(TopDestination.LIST.route) {
                    ListScreen(
                        onSoon = onSoon,
                        onShare = { listId ->
                            navController.navigate(Routes.family(ShareEntityType.LIST, listId))
                        },
                    )
                }
                composable(TopDestination.RECIPES.route) {
                    RecipesScreen(
                        onRecipeClick = { recipeId ->
                            navController.navigate(Routes.recipeDetail(recipeId))
                        },
                        onCreateRecipe = {
                            navController.navigate(Routes.recipeEditor(RecipeEditorViewModel.NEW_RECIPE))
                        },
                    )
                }
                composable(
                    route = Routes.RECIPE_DETAIL,
                    arguments = listOf(navArgument("recipeId") { type = NavType.StringType }),
                ) {
                    RecipeDetailScreen(
                        onBack = {
                            navController.popBackStack()
                            Unit
                        },
                        onEdit = { id ->
                            navController.navigate(Routes.recipeEditor(id))
                        },
                        onShare = { recipeId ->
                            navController.navigate(Routes.family(ShareEntityType.RECIPE, recipeId))
                        },
                        onSoon = onSoon,
                    )
                }
                composable(
                    route = Routes.RECIPE_EDITOR,
                    arguments = listOf(navArgument("recipeId") { type = NavType.StringType }),
                ) {
                    RecipeEditorScreen(
                        onBack = {
                            navController.popBackStack()
                            Unit
                        },
                        onSaved = {
                            navController.popBackStack()
                            Unit
                        },
                    )
                }
                composable(TopDestination.PLAN.route) {
                    PlanScreen(
                        onSoon = onSoon,
                        onOpenRecipe = { recipeId ->
                            navController.navigate(Routes.recipeDetail(recipeId))
                        },
                        onOpenList = {
                            navController.navigate(TopDestination.LIST.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        onShare = { planId ->
                            navController.navigate(Routes.family(ShareEntityType.PLAN, planId))
                        },
                    )
                }
                composable(TopDestination.BASE.route) {
                    BaseScreen(
                        onSoon = onSoon,
                        onShare = { baseId ->
                            navController.navigate(Routes.family(ShareEntityType.BASE, baseId))
                        },
                    )
                }
                composable(
                    route = Routes.FAMILY,
                    arguments = listOf(
                        navArgument("entityType") {
                            type = NavType.StringType
                            defaultValue = ""
                        },
                        navArgument("entityId") {
                            type = NavType.StringType
                            defaultValue = ""
                        },
                    ),
                ) {
                    FamilyScreen(
                        account = account,
                        isDemo = isDemo,
                        onSignOut = onSignOut,
                        onSoon = onSoon,
                    )
                }
            }
        }
    }
}

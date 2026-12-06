package ru.kitchenflow.navigation

import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.kitchenflow.BuildConfig
import ru.kitchenflow.feature.onboarding.AuthViewModel
import ru.kitchenflow.feature.onboarding.OnboardingScreen

@Composable
fun KitchenFlowRoot(
    authViewModel: AuthViewModel = hiltViewModel(),
) {
    val account by authViewModel.account.collectAsStateWithLifecycle()
    val authState by authViewModel.uiState.collectAsStateWithLifecycle()
    val activity = LocalContext.current as? Activity
    var demoMode by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(account) {
        if (account != null) demoMode = false
    }

    if (account == null && !demoMode) {
        OnboardingScreen(
            state = authState,
            isDemoAvailable = BuildConfig.DEBUG,
            onGoogle = { activity?.let(authViewModel::signInWithGoogle) },
            onAnonymous = authViewModel::signInAnonymously,
            onDemo = { demoMode = true },
        )
    } else {
        MainScaffold(
            account = account,
            isDemo = demoMode && account == null,
            onSignOut = {
                demoMode = false
                authViewModel.signOut()
            },
        )
    }
}

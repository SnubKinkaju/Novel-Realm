package com.novelrealm.mobile.app.root

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.app.notify.permission.NotificationPermissionPanel
import com.novelrealm.mobile.app.update.AppUpdatePanel
import com.novelrealm.mobile.app.update.AppUpdateViewModel
import com.novelrealm.mobile.core.data.preferences.ThemeMode
import com.novelrealm.mobile.core.designsystem.theme.AccentPalette
import com.novelrealm.mobile.core.designsystem.theme.NovelRealmTheme
import com.novelrealm.mobile.feature.auth.login.LoginNavigation
import com.novelrealm.mobile.feature.auth.login.LoginScreen
import com.novelrealm.mobile.feature.auth.register.RegisterNavigation
import com.novelrealm.mobile.feature.auth.register.RegisterScreen

/**
 * The entry point of the app: the root navigation once signed in, the sign-in screens otherwise, drawn with the theme
 * of the preferences, under the update prompt. The ViewModels of the root and of the sign-in screens live as long as
 * the activity, outside any navigation graph. The permission to notify is asked once signed in, and never while the
 * update prompt shows: the root reads the prompt from the same ViewModel as its panel, the activity's.
 *
 * The surface paints the background of every screen with the colour of the theme: the full-screen destinations have
 * no Scaffold, and without it they showed the white window of Android, unreadable under the light text of the dark
 * theme. It handles no inset, so no Scaffold nests in another.
 */
@Composable
fun AppRootScreen(
    modifier: Modifier = Modifier,
    viewModel: AppRootViewModel = viewModel(factory = AppRootViewModel.Factory),
    updateViewModel: AppUpdateViewModel = viewModel(factory = AppUpdateViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val update by updateViewModel.uiState.collectAsStateWithLifecycle()
    val darkTheme = when (uiState.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    NovelRealmTheme(darkTheme = darkTheme, accent = AccentPalette.named(uiState.accent.id)) {
        Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            if (uiState.isSignedIn) {
                AppNavHost(
                    onLogout = { viewModel.onAction(AppRootAction.SignOut) },
                    pendingTarget = uiState.pendingTarget,
                    onOpenTarget = { target -> viewModel.onAction(AppRootAction.NotificationOpened(target)) },
                )
            } else {
                SignInFlow(modifier = Modifier.systemBarsPadding())
            }

            AppUpdatePanel()
            NotificationPermissionPanel(canAsk = uiState.isSignedIn && update.offer == null)
        }
    }
}

@Composable
private fun SignInFlow(modifier: Modifier = Modifier) {
    var showRegister by rememberSaveable { mutableStateOf(false) }

    if (showRegister) {
        RegisterScreen(navigation = RegisterNavigation(onOpenLogin = { showRegister = false }), modifier = modifier)
    } else {
        LoginScreen(navigation = LoginNavigation(onOpenRegister = { showRegister = true }), modifier = modifier)
    }
}

package com.novelrealm.mobile.ui.navigation

import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.di.ServiceLocator
import com.novelrealm.mobile.ui.auth.AuthFormState
import com.novelrealm.mobile.ui.auth.AuthViewModel
import com.novelrealm.mobile.ui.auth.LoginActions
import com.novelrealm.mobile.ui.auth.LoginScreen
import com.novelrealm.mobile.ui.auth.RegisterScreen

private data class AuthActions(
    val onLogin: (email: String, password: String) -> Unit,
    val onRegister: (pseudo: String, email: String, password: String) -> Unit,
    val onClearError: () -> Unit,
    val onAcknowledgeExpiry: () -> Unit,
)

/**
 * The entry point of the app: the root navigation once signed in, the sign-in screens otherwise. The [AuthViewModel]
 * lives as long as the activity, so that the sign-in screens and the switch share one session state.
 */
@Composable
fun AppRoot(
    modifier: Modifier = Modifier,
    authViewModel: AuthViewModel = viewModel {
        AuthViewModel(ServiceLocator.authRepository, ServiceLocator.sessionStore)
    },
) {
    val isAuthenticated by authViewModel.isAuthenticated.collectAsState()
    val form by authViewModel.form.collectAsState()
    val sessionExpired by authViewModel.sessionExpired.collectAsState()

    if (isAuthenticated) {
        AppNavHost(onLogout = authViewModel::logout, modifier = modifier)
    } else {
        AuthFlow(
            form = form,
            sessionExpired = sessionExpired,
            actions = AuthActions(
                onLogin = authViewModel::login,
                onRegister = authViewModel::register,
                onClearError = authViewModel::clearError,
                onAcknowledgeExpiry = authViewModel::acknowledgeExpiry,
            ),
            modifier = modifier.systemBarsPadding(),
        )
    }
}

@Composable
private fun AuthFlow(
    form: AuthFormState,
    sessionExpired: Boolean,
    actions: AuthActions,
    modifier: Modifier = Modifier,
) {
    var showRegister by rememberSaveable { mutableStateOf(false) }

    if (showRegister) {
        RegisterScreen(
            form = form,
            onSubmit = actions.onRegister,
            onSwitchToLogin = {
                actions.onClearError()
                showRegister = false
            },
            modifier = modifier,
        )
    } else {
        LoginScreen(
            form = form,
            actions = LoginActions(
                onSubmit = actions.onLogin,
                onSwitchToRegister = {
                    actions.onClearError()
                    showRegister = true
                },
                onAcknowledgeExpiry = actions.onAcknowledgeExpiry,
            ),
            sessionExpired = sessionExpired,
            modifier = modifier,
        )
    }
}

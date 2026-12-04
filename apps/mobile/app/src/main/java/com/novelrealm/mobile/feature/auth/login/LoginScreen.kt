package com.novelrealm.mobile.feature.auth.login

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.core.designsystem.banner.ErrorBanner
import com.novelrealm.mobile.core.designsystem.banner.InfoBanner
import com.novelrealm.mobile.core.designsystem.theme.NovelRealmTheme
import com.novelrealm.mobile.feature.auth.form.AuthField
import com.novelrealm.mobile.feature.auth.form.AuthLayout
import com.novelrealm.mobile.feature.auth.form.AuthTextField
import com.novelrealm.mobile.feature.auth.form.PasswordField
import com.novelrealm.mobile.feature.auth.form.SubmitButton
import com.novelrealm.mobile.feature.auth.form.SubmitButtonStatus

private const val EXPIRED_SESSION_NOTICE = "Ta session a expiré. Reconnecte-toi pour continuer."

@Composable
fun LoginScreen(
    navigation: LoginNavigation,
    modifier: Modifier = Modifier,
    viewModel: LoginViewModel = viewModel(factory = LoginViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LoginContent(
        uiState = uiState,
        onAction = { action ->
            viewModel.onAction(action)

            if (action == LoginAction.OpenRegister) navigation.onOpenRegister()
        },
        modifier = modifier,
    )
}

@Composable
internal fun LoginContent(
    uiState: LoginUiState,
    onAction: (LoginAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    AuthLayout(subtitle = "Ravi de te revoir 📚", modifier = modifier) {
        if (uiState.showsExpiryNotice) {
            InfoBanner(EXPIRED_SESSION_NOTICE)
            Spacer(Modifier.height(16.dp))
        }

        AuthTextField(
            field = AuthField(value = email, label = "Email", enabled = !uiState.isSubmitting),
            onValueChange = { email = it },
            keyboardType = KeyboardType.Email,
        )

        Spacer(Modifier.height(16.dp))
        PasswordField(
            field = AuthField(
                value = password,
                label = "Mot de passe",
                enabled = !uiState.isSubmitting,
                imeAction = ImeAction.Done,
            ),
            onValueChange = { password = it },
        )

        uiState.error?.let { error ->
            Spacer(Modifier.height(16.dp))
            ErrorBanner(error)
        }

        Spacer(Modifier.height(24.dp))
        SubmitButton(
            text = "Se connecter",
            status = SubmitButtonStatus.of(
                canSubmit = uiState.canSubmit(email, password),
                isSubmitting = uiState.isSubmitting,
            ),
            onClick = { onAction(LoginAction.Submit(email, password)) },
        )

        Spacer(Modifier.height(8.dp))
        TextButton(onClick = { onAction(LoginAction.OpenRegister) }, enabled = !uiState.isSubmitting) {
            Text("Pas encore de compte ? S'inscrire")
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun LoginContentPreview() {
    NovelRealmTheme {
        LoginContent(uiState = LoginUiState(), onAction = {})
    }
}

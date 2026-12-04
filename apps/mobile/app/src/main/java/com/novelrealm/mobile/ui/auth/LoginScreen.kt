package com.novelrealm.mobile.ui.auth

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
import com.novelrealm.mobile.ui.banner.ErrorBanner
import com.novelrealm.mobile.ui.banner.InfoBanner
import com.novelrealm.mobile.ui.theme.NovelRealmTheme

private const val EXPIRED_SESSION_NOTICE = "Ta session a expiré. Reconnecte-toi pour continuer."

data class LoginActions(
    val onSubmit: (email: String, password: String) -> Unit,
    val onSwitchToRegister: () -> Unit,
    val onAcknowledgeExpiry: () -> Unit = {},
)

@Composable
fun LoginScreen(
    form: AuthFormState,
    actions: LoginActions,
    modifier: Modifier = Modifier,
    sessionExpired: Boolean = false,
) {
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    val showExpiredNotice = sessionExpired && form.error == null
    val canSubmit = email.isNotBlank() && password.isNotBlank() && !form.isSubmitting

    AuthPage(subtitle = "Ravi de te revoir 📚", modifier = modifier) {
        if (showExpiredNotice) {
            InfoBanner(EXPIRED_SESSION_NOTICE)
            Spacer(Modifier.height(16.dp))
        }

        AuthTextField(
            field = AuthField(value = email, label = "Email", enabled = !form.isSubmitting),
            onValueChange = { email = it },
            keyboardType = KeyboardType.Email,
        )
        Spacer(Modifier.height(16.dp))
        PasswordField(
            field = AuthField(
                value = password,
                label = "Mot de passe",
                enabled = !form.isSubmitting,
                imeAction = ImeAction.Done,
            ),
            onValueChange = { password = it },
        )

        form.error?.let { error ->
            Spacer(Modifier.height(16.dp))
            ErrorBanner(error)
        }

        Spacer(Modifier.height(24.dp))
        SubmitButton(
            text = "Se connecter",
            state = SubmitButtonState.of(canSubmit = canSubmit, isSubmitting = form.isSubmitting),
            onClick = {
                actions.onAcknowledgeExpiry()
                actions.onSubmit(email, password)
            },
        )

        Spacer(Modifier.height(8.dp))
        TextButton(
            onClick = {
                actions.onAcknowledgeExpiry()
                actions.onSwitchToRegister()
            },
            enabled = !form.isSubmitting,
        ) {
            Text("Pas encore de compte ? S'inscrire")
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun LoginScreenPreview() {
    NovelRealmTheme {
        LoginScreen(
            form = AuthFormState(),
            actions = LoginActions(onSubmit = { _, _ -> }, onSwitchToRegister = {}),
        )
    }
}

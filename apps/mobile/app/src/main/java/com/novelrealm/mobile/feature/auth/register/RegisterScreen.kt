package com.novelrealm.mobile.feature.auth.register

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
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
import com.novelrealm.mobile.core.designsystem.theme.NovelRealmTheme
import com.novelrealm.mobile.feature.auth.form.AuthField
import com.novelrealm.mobile.feature.auth.form.AuthLayout
import com.novelrealm.mobile.feature.auth.form.AuthTextField
import com.novelrealm.mobile.feature.auth.form.PasswordField
import com.novelrealm.mobile.feature.auth.form.SubmitButton
import com.novelrealm.mobile.feature.auth.form.SubmitButtonStatus

@Composable
fun RegisterScreen(
    navigation: RegisterNavigation,
    modifier: Modifier = Modifier,
    viewModel: RegisterViewModel = viewModel(factory = RegisterViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    RegisterContent(
        uiState = uiState,
        onAction = { action ->
            viewModel.onAction(action)

            if (action == RegisterAction.OpenLogin) navigation.onOpenLogin()
        },
        modifier = modifier,
    )
}

@Composable
internal fun RegisterContent(
    uiState: RegisterUiState,
    onAction: (RegisterAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    var pseudo by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    AuthLayout(subtitle = "Crée ton compte ✨", modifier = modifier) {
        AuthTextField(
            field = AuthField(value = pseudo, label = "Pseudo (3 à 30 caractères)", enabled = !uiState.isSubmitting),
            onValueChange = { pseudo = it },
        )

        Spacer(Modifier.height(16.dp))
        AuthTextField(
            field = AuthField(value = email, label = "Email", enabled = !uiState.isSubmitting),
            onValueChange = { email = it },
            keyboardType = KeyboardType.Email,
        )

        Spacer(Modifier.height(16.dp))
        PasswordField(
            field = AuthField(
                value = password,
                label = "Mot de passe (8 caractères min.)",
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
            text = "Créer mon compte",
            status = SubmitButtonStatus.of(
                canSubmit = uiState.canSubmit(pseudo, email, password),
                isSubmitting = uiState.isSubmitting,
            ),
            onClick = { onAction(RegisterAction.Submit(pseudo, email, password)) },
        )

        Spacer(Modifier.height(8.dp))
        TextButton(
            onClick = { onAction(RegisterAction.OpenLogin) },
            enabled = !uiState.isSubmitting,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Déjà un compte ? Se connecter")
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun RegisterContentPreview() {
    NovelRealmTheme {
        RegisterContent(uiState = RegisterUiState(), onAction = {})
    }
}

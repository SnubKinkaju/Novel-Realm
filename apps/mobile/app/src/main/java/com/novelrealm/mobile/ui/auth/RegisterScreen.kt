package com.novelrealm.mobile.ui.auth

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
import com.novelrealm.mobile.ui.banner.ErrorBanner
import com.novelrealm.mobile.ui.theme.NovelRealmTheme

// The bounds of the server's validation, checked here only to spare a round trip: the server stays the judge.
private val PSEUDO_LENGTH = 3..30
private const val MINIMUM_PASSWORD_LENGTH = 8

@Composable
fun RegisterScreen(
    form: AuthFormState,
    onSubmit: (pseudo: String, email: String, password: String) -> Unit,
    onSwitchToLogin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var pseudo by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    val pseudoValid = pseudo.trim().length in PSEUDO_LENGTH
    val passwordValid = password.length >= MINIMUM_PASSWORD_LENGTH
    val canSubmit = pseudoValid && email.isNotBlank() && passwordValid && !form.isSubmitting

    AuthPage(subtitle = "Crée ton compte ✨", modifier = modifier) {
        AuthTextField(
            field = AuthField(value = pseudo, label = "Pseudo (3 à 30 caractères)", enabled = !form.isSubmitting),
            onValueChange = { pseudo = it },
        )

        Spacer(Modifier.height(16.dp))
        AuthTextField(
            field = AuthField(value = email, label = "Email", enabled = !form.isSubmitting),
            onValueChange = { email = it },
            keyboardType = KeyboardType.Email,
        )

        Spacer(Modifier.height(16.dp))
        PasswordField(
            field = AuthField(
                value = password,
                label = "Mot de passe (8 caractères min.)",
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
            text = "Créer mon compte",
            state = SubmitButtonState.of(canSubmit = canSubmit, isSubmitting = form.isSubmitting),
            onClick = { onSubmit(pseudo, email, password) },
        )

        Spacer(Modifier.height(8.dp))
        TextButton(
            onClick = onSwitchToLogin,
            enabled = !form.isSubmitting,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Déjà un compte ? Se connecter")
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun RegisterScreenPreview() {
    NovelRealmTheme {
        RegisterScreen(form = AuthFormState(), onSubmit = { _, _, _ -> }, onSwitchToLogin = {})
    }
}

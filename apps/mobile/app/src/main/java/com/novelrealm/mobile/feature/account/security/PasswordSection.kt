package com.novelrealm.mobile.feature.account.security

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.novelrealm.mobile.core.designsystem.banner.ErrorBanner
import com.novelrealm.mobile.core.designsystem.banner.InfoBanner
import com.novelrealm.mobile.core.designsystem.settings.SettingsSection

private val FIELD_SHAPE = RoundedCornerShape(14.dp)

@Composable
internal fun PasswordSection(state: AccountUiState, onFormChange: (PasswordForm) -> Unit, onSubmit: () -> Unit) {
    val form = state.passwordForm

    SettingsSection(title = "Mot de passe") {
        Column(modifier = Modifier.padding(16.dp)) {
            PasswordFeedback(success = state.passwordChanged, error = state.passwordError)

            PasswordField(
                value = form.currentPassword,
                label = "Mot de passe actuel",
                onValueChange = { onFormChange(form.copy(currentPassword = it)) },
            )

            Spacer(Modifier.height(12.dp))
            PasswordField(
                value = form.newPassword,
                label = "Nouveau mot de passe",
                onValueChange = { onFormChange(form.copy(newPassword = it)) },
                hint = PasswordHint(
                    text = "$PASSWORD_MIN_LENGTH caractères minimum",
                    isError = form.isNewPasswordTooShort,
                ),
            )

            Spacer(Modifier.height(12.dp))
            PasswordField(
                value = form.confirmation,
                label = "Confirmer le nouveau mot de passe",
                onValueChange = { onFormChange(form.copy(confirmation = it)) },
                hint = PasswordHint(
                    text = "Les mots de passe ne correspondent pas".takeIf { form.isConfirmationMismatched },
                    isError = form.isConfirmationMismatched,
                ),
            )

            Spacer(Modifier.height(20.dp))
            SubmitPasswordButton(isSubmitting = state.isChangingPassword, enabled = state.canChangePassword, onSubmit)
        }
    }
}

/** The text under a field, which keeps its place even while [text] is null, and whether the field shows as wrong. */
private data class PasswordHint(val text: String?, val isError: Boolean)

@Composable
private fun PasswordFeedback(success: Boolean, error: String?) {
    Column {
        if (success) {
            InfoBanner("Mot de passe modifié avec succès.")
            Spacer(Modifier.height(16.dp))
        }

        if (error != null) {
            ErrorBanner(error)
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun PasswordField(
    value: String,
    label: String,
    onValueChange: (String) -> Unit,
    hint: PasswordHint? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        isError = hint?.isError == true,
        supportingText = hint?.let { { it.text?.let { text -> Text(text) } } },
        visualTransformation = PasswordVisualTransformation(),
        shape = FIELD_SHAPE,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun SubmitPasswordButton(isSubmitting: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = FIELD_SHAPE,
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp),
    ) {
        if (isSubmitting) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary,
            )
        } else {
            Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(8.dp))
            Text("Changer le mot de passe")
        }
    }
}

package com.novelrealm.mobile.feature.auth.form

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation

private const val SHOW_PASSWORD_LABEL = "Afficher"
private const val HIDE_PASSWORD_LABEL = "Masquer"

internal data class AuthField(
    val value: String,
    val label: String,
    val enabled: Boolean = true,
    val imeAction: ImeAction = ImeAction.Next,
)

@Composable
internal fun AuthTextField(
    field: AuthField,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    OutlinedTextField(
        value = field.value,
        onValueChange = onValueChange,
        label = { Text(field.label) },
        singleLine = true,
        enabled = field.enabled,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = field.imeAction),
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
internal fun PasswordField(
    field: AuthField,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var visible by remember { mutableStateOf(false) }

    OutlinedTextField(
        value = field.value,
        onValueChange = onValueChange,
        label = { Text(field.label) },
        singleLine = true,
        enabled = field.enabled,
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = field.imeAction),
        trailingIcon = {
            TextButton(onClick = { visible = !visible }, enabled = field.enabled) {
                Text(
                    text = if (visible) HIDE_PASSWORD_LABEL else SHOW_PASSWORD_LABEL,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        },
        modifier = modifier.fillMaxWidth(),
    )
}

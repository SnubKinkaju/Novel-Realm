package com.novelrealm.mobile.ui.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.novelrealm.mobile.ui.theme.NovelRealmWordmark

private const val SHOW_PASSWORD_LABEL = "Afficher"
private const val HIDE_PASSWORD_LABEL = "Masquer"
private const val SUBTITLE_ALPHA = 0.7f

data class AuthField(
    val value: String,
    val label: String,
    val enabled: Boolean = true,
    val imeAction: ImeAction = ImeAction.Next,
)

enum class SubmitButtonState {
    READY,
    DISABLED,
    LOADING;

    companion object {
        fun of(canSubmit: Boolean, isSubmitting: Boolean): SubmitButtonState = when {
            isSubmitting -> LOADING
            canSubmit -> READY
            else -> DISABLED
        }
    }
}

@Composable
fun AuthPage(
    subtitle: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        NovelRealmWordmark()
        Spacer(Modifier.height(8.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = SUBTITLE_ALPHA),
        )
        Spacer(Modifier.height(32.dp))
        content()
    }
}

@Composable
fun AuthTextField(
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
fun PasswordField(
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

@Composable
fun SubmitButton(
    text: String,
    state: SubmitButtonState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick = onClick,
        enabled = state == SubmitButtonState.READY,
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp),
    ) {
        if (state == SubmitButtonState.LOADING) {
            CircularProgressIndicator(
                modifier = Modifier.height(20.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary,
            )
        } else {
            Text(text, style = MaterialTheme.typography.titleMedium)
        }
    }
}

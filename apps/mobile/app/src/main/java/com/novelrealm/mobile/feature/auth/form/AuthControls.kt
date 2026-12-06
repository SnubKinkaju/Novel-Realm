// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.auth.form

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import com.novelrealm.mobile.core.designsystem.button.NrButton
import com.novelrealm.mobile.core.designsystem.button.NrButtonSpec
import com.novelrealm.mobile.core.designsystem.button.NrButtonStatus
import com.novelrealm.mobile.core.designsystem.field.NrFieldEvents
import com.novelrealm.mobile.core.designsystem.field.NrFieldKind
import com.novelrealm.mobile.core.designsystem.field.NrFieldModel
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace

@Composable
internal fun AuthTextField(field: NrFieldModel, events: NrFieldEvents, modifier: Modifier = Modifier) {
    var visible by remember { mutableStateOf(false) }
    val password = field.kind == NrFieldKind.Password

    OutlinedTextField(
        value = field.value, onValueChange = events.onChange,
        modifier = modifier.fillMaxWidth().semantics {
            field.autofill?.let { contentType = it }
            field.error?.let { error(it) }
        },
        label = { Text(field.label) }, enabled = field.enabled, singleLine = true,
        isError = field.error != null,
        supportingText = field.error?.let { { Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite }) } },
        visualTransformation = if (password && !visible) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = field.keyboardOptions, keyboardActions = events.keyboardActions,
        trailingIcon = if (password) ({
            val label = if (visible) "Masquer" else "Afficher"
            TextButton(onClick = { visible = !visible }, enabled = field.enabled,
                modifier = Modifier.semantics { contentDescription = "$label le mot de passe" }) {
                Text(label, style = MaterialTheme.typography.labelSmall)
            }
        }) else null,
    )
}

@Composable
internal fun AuthButtons(mode: AuthFormMode, primary: NrButtonStatus, onClick: () -> Unit, onSwitch: (() -> Unit)?) {
    val busy = primary == NrButtonStatus.Loading
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        NrButton(NrButtonSpec(mode.submitLabel, state = primary), onClick, Modifier.fillMaxWidth())

        if (onSwitch == null) return@Column

        Spacer(Modifier.height(NrSpace.sm))
        TextButton(onClick = onSwitch, enabled = !busy,
            modifier = if (mode == AuthFormMode.Register) Modifier.fillMaxWidth() else Modifier) {
            Text(mode.switchLabel)
        }
    }
}

package com.novelrealm.mobile.core.designsystem.text

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics

@Composable
fun NrText(role: NrTextRole, text: String, modifier: Modifier = Modifier) {
    val type = MaterialTheme.typography
    val style = when (role) {
        NrTextRole.Display -> type.displaySmall
        NrTextRole.Headline -> type.headlineMedium
        NrTextRole.Title -> type.titleLarge
        NrTextRole.Section -> type.titleMedium
        NrTextRole.Item -> type.titleSmall
        NrTextRole.Body -> type.bodyLarge
        NrTextRole.Secondary -> type.bodyMedium
        NrTextRole.Label -> type.labelLarge
        NrTextRole.Meta -> type.labelMedium
    }

    Text(text = text, style = style, modifier = if (role.isHeading) modifier.semantics { heading() } else modifier)
}

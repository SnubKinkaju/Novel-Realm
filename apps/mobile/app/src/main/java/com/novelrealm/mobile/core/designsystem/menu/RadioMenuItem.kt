// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.designsystem.menu

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics

@Composable
internal fun RadioMenuItem(label: String, checked: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    DropdownMenuItem(text = { Text(label) }, onClick = onClick, trailingIcon = {
        val icon = if (checked) Icons.Rounded.RadioButtonChecked else Icons.Rounded.RadioButtonUnchecked
        Icon(icon, null, tint = if (checked) MaterialTheme.colorScheme.primary else LocalContentColor.current)
    }, modifier = modifier.semantics { role = Role.RadioButton; selected = checked })
}

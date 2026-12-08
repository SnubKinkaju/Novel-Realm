// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.designsystem.preference

import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role

@Composable
fun CheckboxPreferenceWidget(title: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit, enabled: Boolean =
    true) {
    CheckboxPreferenceWidget(TogglePreference(title, checked, PreferenceOptions(enabled = enabled)), onCheckedChange)
}

@Composable
fun CheckboxPreferenceWidget(preference: TogglePreference, onCheckedChange: (Boolean) -> Unit, modifier: Modifier =
    Modifier) {
    val (title, checked, options) = preference
    val input = modifier.toggleable(checked, options.enabled, Role.Checkbox, onValueChange = onCheckedChange)
    TextPreferenceWidget(title, input, options.copy(widget = {
        Checkbox(checked, onCheckedChange = null, enabled = options.enabled)
    }))
}

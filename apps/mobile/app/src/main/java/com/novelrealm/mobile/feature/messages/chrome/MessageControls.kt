package com.novelrealm.mobile.feature.messages.chrome

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.TextFieldValue
import com.novelrealm.mobile.core.designsystem.button.NrIconButton
import com.novelrealm.mobile.core.designsystem.button.NrIconButtonSpec
import com.novelrealm.mobile.core.designsystem.field.NrSearchEvents
import com.novelrealm.mobile.core.designsystem.field.NrSearchField
import com.novelrealm.mobile.core.designsystem.menu.NrMenu
import com.novelrealm.mobile.core.designsystem.menu.NrMenuItemSpec
import com.novelrealm.mobile.core.designsystem.menu.NrMenuSpec
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace

@Composable
internal fun MessageSearch(query: String, onChange: (String) -> Unit, label: String = "Rechercher") {
    var field by remember { mutableStateOf(TextFieldValue(query)) }
    val visible = if (field.text == query) field else field.copy(text = query)
    NrSearchField(visible, NrSearchEvents(label, {
        field = it
        onChange(it.text)
    }), Modifier.fillMaxWidth().padding(horizontal = NrSpace.lg, vertical = NrSpace.sm))
}

@Composable
internal fun MessageOptions(commands: List<NrMenuItemSpec>) {
    var open by remember { mutableStateOf(false) }
    NrMenu(NrMenuSpec(open, commands), { open = false }) {
        NrIconButton(NrIconButtonSpec("Options", Icons.Outlined.MoreVert), { open = true })
    }
}

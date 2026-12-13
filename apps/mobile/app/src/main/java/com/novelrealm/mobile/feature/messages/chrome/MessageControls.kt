package com.novelrealm.mobile.feature.messages.chrome

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.setValue
import com.novelrealm.mobile.core.designsystem.button.NrIconButton
import com.novelrealm.mobile.core.designsystem.button.NrIconButtonSpec
import com.novelrealm.mobile.core.designsystem.menu.NrMenu
import com.novelrealm.mobile.core.designsystem.menu.NrMenuItemSpec
import com.novelrealm.mobile.core.designsystem.menu.NrMenuSpec

@Composable
internal fun MessageOptions(commands: List<NrMenuItemSpec>) {
    var open by remember { mutableStateOf(false) }
    NrMenu(NrMenuSpec(open, commands), { open = false }) {
        NrIconButton(NrIconButtonSpec(
            stringResource(com.novelrealm.mobile.R.string.messages_conversation_options_label),
            Icons.Outlined.MoreVert),
            { open = true })
    }
}

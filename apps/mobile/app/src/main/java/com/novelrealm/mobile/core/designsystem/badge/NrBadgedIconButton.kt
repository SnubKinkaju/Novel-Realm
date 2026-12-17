package com.novelrealm.mobile.core.designsystem.badge

import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.novelrealm.mobile.core.designsystem.icon.NrIcon
import com.novelrealm.mobile.core.designsystem.icon.NrIconSpec
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole

@Composable
fun NrBadgedIconButton(action: NrBadgedIconSpec, onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick, modifier.semantics { contentDescription = action.description }) {
        BadgedBox(badge = {
            action.badge?.let { Badge { NrText(NrTextRole.Inherit, it) } }
        }, Modifier.clearAndSetSemantics {}) {
            NrIcon(NrIconSpec(action.icon))
        }
    }
}

// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.explore.sourcefilter

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.novelrealm.mobile.core.designsystem.icon.NrIcon
import com.novelrealm.mobile.core.designsystem.icon.NrIconSpec
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole

@Composable
internal fun CollapsibleBox(heading: String, content: @Composable () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val expandedLabel = stringResource(com.novelrealm.mobile.R.string.explore_expanded_state)
    val collapsedLabel = stringResource(com.novelrealm.mobile.R.string.explore_collapsed_state)

    Column {
        Row(Modifier.fillMaxWidth().clickable { expanded = !expanded }
            .semantics { stateDescription = if (expanded) expandedLabel else collapsedLabel }
            .padding(horizontal = NrSpace.xxl, vertical = NrSpace.md)) {
            NrText(NrTextRole.Section, heading)

            Spacer(Modifier.weight(1f))

            NrIcon(NrIconSpec(if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown))
        }

        AnimatedVisibility(visible = expanded) {
            content()
        }
    }
}

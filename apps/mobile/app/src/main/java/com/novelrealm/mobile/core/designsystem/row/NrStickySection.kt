// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.designsystem.row

import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace

@Composable
fun NrStickySection(title: String, modifier: Modifier = Modifier, pinned: Boolean = false,
    trailing: @Composable (() -> Unit)? = null) {
    Row(modifier.fillMaxWidth().zIndex(if (pinned) 1f else 0f).background(MaterialTheme.colorScheme.background),
        verticalAlignment = Alignment.CenterVertically) {
        ListGroupHeader(title, Modifier.weight(1f))
        trailing?.let { Box(Modifier.padding(end = NrSpace.lg)) { it() } }
    }
}

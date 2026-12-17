package com.novelrealm.mobile.feature.profile.content

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.novelrealm.mobile.core.designsystem.icon.NrIcon
import com.novelrealm.mobile.core.designsystem.icon.NrIconSpec
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.core.designsystem.theme.ContentAlpha

/** The empty state of a tab: a muted icon over one line, centred in the room the tab leaves below the header. */
@Composable
internal fun TabPlaceholder(icon: ImageVector, message: String, modifier: Modifier = Modifier) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    Column(modifier.fillMaxWidth().padding(vertical = NrSpace.hero, horizontal = NrSpace.xxl),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(NrSpace.md)) {
        NrIcon(NrIconSpec(icon, null), Modifier.size(NrSize.touch),
            tint = muted.copy(alpha = ContentAlpha.SECONDARY))
        CompositionLocalProvider(LocalContentColor provides muted) { NrText(NrTextRole.Secondary, message) }
    }
}

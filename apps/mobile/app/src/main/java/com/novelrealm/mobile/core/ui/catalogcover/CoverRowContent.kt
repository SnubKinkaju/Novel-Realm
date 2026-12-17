package com.novelrealm.mobile.core.ui.catalogcover

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.style.TextOverflow
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSocialGeometry
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextOptions
import com.novelrealm.mobile.core.designsystem.text.NrTextRole

internal data class CoverRowContent(val title: String, val artwork: @Composable (Modifier) -> Unit,
    val titleAlpha: Float = 1f)

@Composable
internal fun CoverListRow(content: CoverRowContent, modifier: Modifier = Modifier, trailing: @Composable () -> Unit) {
    Row(modifier.fillMaxWidth().heightIn(min = NrSize.row).padding(horizontal = NrSpace.lg, vertical = NrSpace.sm),
        verticalAlignment = Alignment.CenterVertically) {
        content.artwork(Modifier.size(NrSocialGeometry.cover))
        NrText(NrTextRole.Secondary, content.title,
            Modifier.weight(1f).padding(horizontal = NrSpace.lg).alpha(content.titleAlpha),
            NrTextOptions(maxLines = 2, overflow = TextOverflow.Ellipsis))
        trailing()
    }
}

// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.settings.storage

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.offline.StorageSpace
import com.novelrealm.mobile.core.designsystem.spacing.padding
import com.novelrealm.mobile.core.designsystem.theme.ContentAlpha
import com.novelrealm.mobile.core.designsystem.theme.header

private val BarHeight = 12.dp

/** Mihon's gauge of the storage: how full the storage holding the downloads is, and what it has left. */
@Composable
internal fun StorageInfo(space: StorageSpace?, format: (Long) -> String) {
    val available = space?.available ?: 0L
    val total = space?.total ?: 0L
    Column(Modifier.fillMaxWidth().padding(MaterialTheme.padding.medium),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.extraSmall)) {
        Text(stringResource(R.string.settings_storage_internal_label), style = MaterialTheme.typography.header)
        LinearProgressIndicator({ if (total > 0) 1 - available / total.toFloat() else 0f },
            Modifier.clip(MaterialTheme.shapes.small).fillMaxWidth().height(BarHeight))
        Text(stringResource(R.string.settings_storage_available_total_message, format(available), format(total)),
            Modifier.alpha(ContentAlpha.SECONDARY),
            style = MaterialTheme.typography.bodySmall)
    }
}

// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/presentation/more/settings/screen/data/
// StorageInfo.kt.
// Modified for Novel Realm: one storage, the app's own, measured by the view model rather than in the composable; the
// downloads' share is told under the gauge.
package com.novelrealm.mobile.feature.settings.storage

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.download.storage.StorageUsage
import com.novelrealm.mobile.core.designsystem.placeholder.NrProgress
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.spacing.padding
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.core.designsystem.theme.ContentAlpha

private val BarHeight = NrSpace.md

/** Mihon's gauge of the storage: how full the storage holding the downloads is, and what it has left. */
@Composable
internal fun StorageInfo(usage: StorageUsage?, format: (Long) -> String, modifier: Modifier = Modifier) {
    val available = usage?.downloads?.available ?: 0L
    val total = usage?.downloads?.total ?: 0L
    val count = usage?.downloadCount ?: 0

    Column(modifier.fillMaxWidth().padding(MaterialTheme.padding.medium),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.extraSmall)) {
        NrText(NrTextRole.Header, stringResource(R.string.settings_storage_internal_label))
        NrProgress({ if (total > 0) 1 - available / total.toFloat() else 0f },
            Modifier.clip(MaterialTheme.shapes.small).fillMaxWidth().height(BarHeight))
        NrText(NrTextRole.Detail,
            stringResource(R.string.settings_storage_available_total_message, format(available), format(total)),
            Modifier.alpha(ContentAlpha.SECONDARY))
        NrText(NrTextRole.Detail, pluralStringResource(R.plurals.settings_downloaded_chapters_count, count, count),
            Modifier.alpha(ContentAlpha.SECONDARY))
    }
}

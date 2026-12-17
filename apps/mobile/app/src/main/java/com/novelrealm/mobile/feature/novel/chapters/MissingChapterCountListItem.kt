// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/presentation/manga/components/
// MissingChapterCountListItem.kt and ChapterHeader.kt.
// Modified for Novel Realm: the paddings of the kit, the header's count as the novel page of main wrote it, and a
// loading label in place of the count while a first listing grows.
package com.novelrealm.mobile.feature.novel.chapters

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.surface.NrDivider
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextOptions
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.core.designsystem.text.resolve
import com.novelrealm.mobile.core.ui.novel.chapterCountLabel

private const val SECONDARY_ALPHA = 0.78f

/** Mihon's line between two chapters whose numbers skip [count] others. */
@Composable
internal fun MissingChapterCountListItem(count: Int, modifier: Modifier = Modifier) {
    Row(modifier.padding(horizontal = NrSpace.lg, vertical = NrSpace.sm).alpha(SECONDARY_ALPHA),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(NrSpace.lg)) {
        NrDivider(Modifier.weight(1f))
        NrText(NrTextRole.Meta, pluralStringResource(R.plurals.novel_missing_chapter_count, count, count))
        NrDivider(Modifier.weight(1f))
    }
}

/**
 * Mihon's header of the chapter list: their count, which opens the chapter settings, and how many are missing. A null
 * [count] is a list that still grows: it tells it loads rather than a count that changes with each of the site's pages.
 */
@Composable
internal fun ChapterListHeader(count: Int?, missingCount: Int, enabled: Boolean, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(enabled = enabled, onClick = onClick)
        .padding(horizontal = NrSpace.lg, vertical = NrSpace.xs),
        verticalArrangement = Arrangement.spacedBy(NrSpace.xs)) {
        val label = if (count == null) {
            stringResource(R.string.novel_chapters_loading_label)
        } else {
            chapterCountLabel(count).resolve()
        }

        NrText(NrTextRole.Section, label, options = NrTextOptions(color = MaterialTheme.colorScheme.onBackground))

        if (missingCount > 0) {
            NrText(NrTextRole.Detail,
                pluralStringResource(R.plurals.novel_missing_chapter_count, missingCount, missingCount),
                options = NrTextOptions(maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.error.copy(alpha = SECONDARY_ALPHA)))
        }
    }
}

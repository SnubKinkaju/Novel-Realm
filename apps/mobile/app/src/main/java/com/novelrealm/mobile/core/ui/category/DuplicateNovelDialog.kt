// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/presentation/manga/DuplicateMangaDialog.kt.
// Modified for Novel Realm: manga renamed novel; the duplicates as values the screen gives, their source's name
// included, and the callbacks in one DuplicateNovelActions; the cards share the height of the tallest through the
// row's intrinsic height rather than by measuring their text.
package com.novelrealm.mobile.core.ui.category

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachMoney
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.badge.Badge
import com.novelrealm.mobile.core.designsystem.badge.BadgeGroup
import com.novelrealm.mobile.core.designsystem.preference.PreferenceOptions
import com.novelrealm.mobile.core.designsystem.preference.TextPreferenceWidget
import com.novelrealm.mobile.core.designsystem.sheet.AdaptiveSheet
import com.novelrealm.mobile.core.designsystem.spacing.padding
import com.novelrealm.mobile.core.designsystem.theme.ContentAlpha
import com.novelrealm.mobile.core.ui.novel.NovelCover

private val CARD_WIDTH = 150.dp
private val DETAIL_ICON_SIZE = 16.dp
private val SHEET_PADDING = 24.dp
private val BUTTON_MIN_HEIGHT = 56.dp
private const val TITLE_LINES = 2

/**
 * Mihon's sheet before a novel joins the library when novels of the same title are in it already: each shown as a
 * card, a tap on one to migrate from it, a long press to open it, and the choice to add this one anyway.
 */
@Composable
fun DuplicateNovelDialog(duplicates: List<DuplicateNovelCard>, actions: DuplicateNovelActions,
    modifier: Modifier = Modifier) {
    val sides = Modifier.padding(horizontal = SHEET_PADDING)

    AdaptiveSheet(onDismissRequest = actions.onDismissRequest, modifier = modifier) {
        Column(Modifier.padding(vertical = SHEET_PADDING).verticalScroll(rememberScrollState()).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.medium)) {
            Text(stringResource(R.string.ui_duplicate_title), sides.padding(top = MaterialTheme.padding.small),
                style = MaterialTheme.typography.headlineMedium)
            Text(stringResource(R.string.ui_duplicate_message), sides, style = MaterialTheme.typography.bodyMedium)

            Row(Modifier.height(IntrinsicSize.Max).horizontalScroll(rememberScrollState()).then(sides),
                horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small)) {
                duplicates.forEach { DuplicateNovelItem(it, actions, Modifier.fillMaxHeight()) }
            }

            Column(sides) {
                HorizontalDivider()
                TextPreferenceWidget(stringResource(R.string.ui_duplicate_add_label), Modifier.clip(CircleShape),
                    PreferenceOptions(icon = Icons.Rounded.Add)) {
                    actions.onDismissRequest()
                    actions.onConfirm()
                }
            }

            OutlinedButton(actions.onDismissRequest, sides.padding(bottom = MaterialTheme.padding.medium)
                .heightIn(min = BUTTON_MIN_HEIGHT).fillMaxWidth()) {
                Text(stringResource(R.string.common_cancel),
                    Modifier.padding(vertical = MaterialTheme.padding.extraSmall),
                    color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

/** A novel of the library of the same title, as the sheet shows it; [status] is Mihon's status number. */
data class DuplicateNovelCard(
    val id: Long,
    val title: String,
    val coverUrl: String?,
    val author: String?,
    val artist: String?,
    val status: Long,
    val chapterCount: Long,
    val source: DuplicateSource,
)

/** The source of a duplicate, and whether its extension is still there. */
data class DuplicateSource(val name: String, val installed: Boolean)

/** What the sheet does: closed, the novel added anyway, a duplicate opened or migrated from. */
data class DuplicateNovelActions(
    val onDismissRequest: () -> Unit,
    val onConfirm: () -> Unit,
    val onOpenNovel: (novelId: Long) -> Unit,
    val onMigrate: (novelId: Long) -> Unit,
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DuplicateNovelItem(duplicate: DuplicateNovelCard, actions: DuplicateNovelActions,
    modifier: Modifier = Modifier) {
    Column(modifier.width(CARD_WIDTH).clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.surface)
        .combinedClickable(onLongClick = { actions.onOpenNovel(duplicate.id) }, onClick = {
            actions.onDismissRequest()
            actions.onMigrate(duplicate.id)
        })
        .padding(MaterialTheme.padding.small)) {
        Box {
            NovelCover(duplicate.coverUrl, duplicate.title, Modifier.fillMaxWidth())
            BadgeGroup(Modifier.padding(4.dp).align(Alignment.TopStart)) {
                Badge(pluralStringResource(R.plurals.ui_chapter_total_count, duplicate.chapterCount.toInt(),
                    duplicate.chapterCount.toInt()))
            }
        }

        Spacer(Modifier.height(MaterialTheme.padding.extraSmall))

        Text(duplicate.title, style = MaterialTheme.typography.titleSmall, overflow = TextOverflow.Ellipsis,
            maxLines = TITLE_LINES)

        if (!duplicate.author.isNullOrBlank()) DetailRow(duplicate.author, Icons.Rounded.Person, TITLE_LINES)

        if (!duplicate.artist.isNullOrBlank() && duplicate.author != duplicate.artist) {
            DetailRow(duplicate.artist, Icons.Filled.Brush, TITLE_LINES)
        }

        val status = NovelStatusLabel.of(duplicate.status)

        DetailRow(stringResource(status.label), status.icon)

        Spacer(Modifier.weight(1f))

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            if (!duplicate.source.installed) {
                Icon(Icons.Filled.Warning, null, Modifier.size(DETAIL_ICON_SIZE),
                    tint = MaterialTheme.colorScheme.error)
            }

            Text(duplicate.source.name, style = MaterialTheme.typography.labelSmall, overflow = TextOverflow.Ellipsis,
                maxLines = 1)
        }
    }
}

@Composable
private fun DetailRow(text: String, icon: ImageVector, maxLines: Int = 1) {
    Row(Modifier.alpha(ContentAlpha.SECONDARY).padding(top = MaterialTheme.padding.extraSmall),
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.extraSmall),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(DETAIL_ICON_SIZE))
        Text(text, style = MaterialTheme.typography.bodySmall, overflow = TextOverflow.Ellipsis, maxLines = maxLines)
    }
}

/** The label and the icon of each of Mihon's status numbers. */
private enum class NovelStatusLabel(val label: Int, val icon: ImageVector) {
    UNKNOWN(R.string.ui_novel_status_unknown_label, Icons.Rounded.Block),
    ONGOING(R.string.ui_novel_status_ongoing_label, Icons.Rounded.Schedule),
    COMPLETED(R.string.ui_novel_status_completed_label, Icons.Rounded.DoneAll),
    LICENSED(R.string.ui_novel_status_licensed_label, Icons.Rounded.AttachMoney),
    PUBLISHING_FINISHED(R.string.ui_novel_status_publishing_finished_label, Icons.Rounded.Check),
    CANCELLED(R.string.ui_novel_status_cancelled_label, Icons.Rounded.Close),
    ON_HIATUS(R.string.ui_novel_status_on_hiatus_label, Icons.Filled.Pause),
    ;

    companion object {
        fun of(status: Long): NovelStatusLabel = entries.getOrElse(status.toInt()) { UNKNOWN }
    }
}

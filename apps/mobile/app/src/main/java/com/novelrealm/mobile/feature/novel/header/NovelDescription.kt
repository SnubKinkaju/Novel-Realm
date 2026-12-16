// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, ExpandableMangaDescription of app/src/main/java/eu/kanade/presentation/manga/
// components/MangaInfoHeader.kt and MangaNotesSection.kt.
// Modified for Novel Realm: the description of the novel page of main, NovelDescriptionSection, retyped to the phone's
// row; the notes in Markdown above the description, as Mihon's MangaSummary lays them, cut to the description's
// collapsed lines until it expands.
package com.novelrealm.mobile.feature.novel.header

import android.content.ClipData
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.toClipEntry
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.novel.Novel
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.spacing.WrappingRow
import com.novelrealm.mobile.core.designsystem.theme.ContentAlpha
import com.novelrealm.mobile.core.ui.markdown.MarkdownRender
import kotlinx.coroutines.launch

private const val COLLAPSED_LINES = 3

/** What the description does: search a genre in the novel's source, or open the notes. */
internal class NovelDescriptionActions(val onGenre: (String) -> Unit, val onEditNotes: () -> Unit)

/**
 * Mihon's expandable description, its genres and the member's notes, [initiallyExpanded] as Mihon's: beside the
 * chapters of a wide screen, and on a phone when the page was opened from a source.
 */
@Composable
internal fun NovelDescription(novel: Novel, initiallyExpanded: Boolean, actions: NovelDescriptionActions) {
    var expanded by rememberSaveable(novel.id) { mutableStateOf(initiallyExpanded) }
    val genres = novel.genre.orEmpty()
    val noted = novel.notes.isNotBlank()

    Column(Modifier.fillMaxWidth()) {
        if (noted) NotesSection(novel.notes, expanded, actions.onEditNotes)

        DescriptionText(novel.description.orEmpty(), expanded, top = if (noted) 0.dp else NrSpace.sm) {
            expanded = !expanded
        }

        if (genres.isNotEmpty()) GenreChips(genres, expanded, actions.onGenre)
    }
}

@Composable
private fun DescriptionText(description: String, expanded: Boolean, top: Dp, onClick: () -> Unit) {
    Box(Modifier.fillMaxWidth().padding(start = NrSpace.lg, end = NrSpace.lg, top = top)
        .animateContentSize().clipToBounds().clickable(onClick = onClick)) {
        Text(description.ifBlank { stringResource(R.string.novel_description_empty) },
            Modifier.padding(bottom = if (expanded) 24.dp else 0.dp),
            color = LocalContentColor.current.copy(alpha = ContentAlpha.SECONDARY),
            style = MaterialTheme.typography.bodyMedium,
            minLines = if (expanded) 1 else COLLAPSED_LINES,
            maxLines = if (expanded) Int.MAX_VALUE else COLLAPSED_LINES)
        DescriptionChevron(expanded, Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun DescriptionChevron(expanded: Boolean, modifier: Modifier = Modifier) {
    val background = MaterialTheme.colorScheme.background

    Box(modifier.fillMaxWidth().height(24.dp)
        .background(Brush.verticalGradient(listOf(Color.Transparent, background))),
        contentAlignment = Alignment.Center) {
        Icon(if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
            stringResource(if (expanded) R.string.novel_description_collapse_description
                else R.string.novel_description_expand_description),
            Modifier.background(Brush.radialGradient(listOf(background, Color.Transparent))))
    }
}

/**
 * Mihon's notes above the description, in Markdown, which an expanded description lets the member edit; the divider
 * under them sits closer once expanded, as in MangaNotesSection.
 */
@Composable
private fun NotesSection(notes: String, expanded: Boolean, onEditNotes: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = NrSpace.sm), horizontalAlignment = Alignment.CenterHorizontally) {
        val lineHeight = with(LocalDensity.current) { MaterialTheme.typography.bodyMedium.lineHeight.toDp() }
        val height = if (expanded) Modifier else Modifier.heightIn(max = lineHeight * COLLAPSED_LINES).clipToBounds()

        SelectionContainer {
            MarkdownRender(notes, Modifier.fillMaxWidth().padding(horizontal = NrSpace.lg).then(height))
        }

        if (expanded) {
            TextButton(onEditNotes) {
                Icon(Icons.Outlined.EditNote, null)
                Text(stringResource(R.string.novel_edit_notes_label), Modifier.padding(start = NrSpace.xs))
            }
        }

        HorizontalDivider(Modifier.padding(top = if (expanded) 0.dp else NrSpace.md,
            bottom = if (expanded) NrSpace.lg else NrSpace.md))
    }
}

@Composable
private fun GenreChips(genres: List<String>, expanded: Boolean, search: (String) -> Unit) {
    val modifier = Modifier.fillMaxWidth().padding(top = 20.dp, bottom = NrSpace.md).animateContentSize()

    if (expanded) {
        WrappingRow(NrSpace.xs, modifier.padding(horizontal = NrSpace.lg)) { genres.forEach { GenreChip(it, search) } }
    } else {
        LazyRow(modifier, contentPadding = PaddingValues(horizontal = NrSpace.lg),
            horizontalArrangement = Arrangement.spacedBy(NrSpace.xs)) {
            items(genres) { GenreChip(it, search) }
        }
    }
}

@Composable
private fun GenreChip(genre: String, search: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val genreLabel = stringResource(R.string.novel_genre_label)

    Box {
        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
            SuggestionChip(onClick = { open = true }, modifier = Modifier.padding(vertical = NrSpace.xs),
                label = { Text(genre, style = MaterialTheme.typography.bodySmall) })
        }

        DropdownMenu(open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text(stringResource(R.string.common_search)) }, onClick = {
                open = false
                search(genre)
            })

            DropdownMenuItem(text = { Text(stringResource(R.string.novel_copy_genre_label)) }, onClick = {
                open = false
                scope.launch { clipboard.setClipEntry(ClipData.newPlainText(genreLabel, genre).toClipEntry()) }
            })
        }
    }
}

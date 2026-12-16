// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, toggleSelection, toggleAllSelection and invertSelection of
// app/src/main/java/eu/kanade/tachiyomi/ui/manga/MangaViewModel.kt.
// Modified for Novel Realm: split out of the view model, the range kept beside the ids it selects.
package com.novelrealm.mobile.feature.novel.selection

import com.novelrealm.mobile.core.data.chapter.Chapter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** A change of the selection of a chapter, as a tap or a long press makes it. */
data class SelectionChange(val chapterId: Long, val selected: Boolean, val fromLongPress: Boolean)

/** What the bar does to the selected chapters; no [onDownload] while the novel's source is missing. */
internal class SelectionCommands(
    val onBookmark: (Boolean) -> Unit,
    val onMarkRead: (Boolean) -> Unit,
    val onMarkPreviousRead: () -> Unit,
    val onDownload: (() -> Unit)?,
    val onDelete: () -> Unit,
)

/**
 * Mihon's selection of chapters: a long press selects the chapters between the first and the last selected, and the
 * range follows the taps that grow or shrink it. Its positions are those of the list as shown, [chapters].
 */
internal class NovelSelection {

    private val selected = MutableStateFlow<Set<Long>>(emptySet())
    private var first = NONE
    private var last = NONE

    val ids: StateFlow<Set<Long>> = selected.asStateFlow()

    fun toggle(chapters: List<Chapter>, change: SelectionChange) {
        val index = chapters.indexOfFirst { it.id == change.chapterId }
        val ids = HashSet(selected.value)

        if (index < 0 || (change.chapterId in ids) == change.selected) return

        val firstSelection = chapters.none { it.id in ids }

        if (change.selected) ids += change.chapterId else ids -= change.chapterId

        when {
            change.selected && change.fromLongPress -> selectRange(chapters, index, firstSelection, ids)
            !change.fromLongPress -> moveBounds(chapters, index, change.selected, ids)
        }

        selected.value = ids
    }

    fun all(chapters: List<Chapter>, select: Boolean) {
        selected.value = if (select) chapters.mapTo(HashSet()) { it.id } else emptySet()
        resetBounds()
    }

    fun invert(chapters: List<Chapter>) {
        val ids = selected.value

        selected.value = chapters.filterNot { it.id in ids }.mapTo(HashSet()) { it.id }
        resetBounds()
    }

    fun clear() = all(emptyList(), select = false)

    private fun selectRange(chapters: List<Chapter>, index: Int, firstSelection: Boolean, ids: MutableSet<Long>) {
        if (firstSelection) {
            first = index
            last = index

            return
        }

        val range = when {
            index < first -> (index + 1 until first).also { first = index }
            index > last -> (last + 1 until index).also { last = index }
            else -> IntRange.EMPTY
        }

        range.forEach { ids += chapters[it].id }
    }

    private fun moveBounds(chapters: List<Chapter>, index: Int, selected: Boolean, ids: Set<Long>) {
        when {
            !selected && index == first -> first = chapters.indexOfFirst { it.id in ids }
            !selected && index == last -> last = chapters.indexOfLast { it.id in ids }
            selected && index < first -> first = index
            selected && index > last -> last = index
        }
    }

    private fun resetBounds() {
        first = NONE
        last = NONE
    }

    private companion object {
        const val NONE = -1
    }
}

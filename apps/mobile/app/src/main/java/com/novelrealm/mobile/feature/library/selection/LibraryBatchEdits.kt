// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/tachiyomi/ui/library/LibraryViewModel.kt
// (markReadSelection, removeMangas, setMangaCategories, getCategoryIds and openChangeCategoryDialog).
// Modified for Novel Realm: manga renamed novel; a removal keeps when each novel entered the library, so that Undo
// puts it back as it was, with no dialog first; the downloads deleted only when the member answers the notice that
// follows, in place of the dialog's box.
package com.novelrealm.mobile.feature.library.selection

import com.novelrealm.mobile.core.data.category.Category
import com.novelrealm.mobile.core.data.cover.removeCovers
import com.novelrealm.mobile.core.data.library.shelf.LibraryShelfRepository
import com.novelrealm.mobile.core.preference.checkbox.CheckboxChoice
import com.novelrealm.mobile.feature.library.pipeline.LibraryItem
import kotlin.time.Instant

/** What a selection of the library changes, each through the interactor Mihon calls. */
class LibraryBatchEdits(private val repository: LibraryShelfRepository) {

    suspend fun markRead(novelIds: Collection<Long>, read: Boolean) {
        repository.setRead(novelIds, read)
    }

    /**
     * Takes [items] out of the library and deletes the covers kept of them, as Mihon's removeMangas does, and returns
     * when each had entered it, for Undo to give back.
     */
    suspend fun remove(items: List<LibraryItem>): Map<Long, Instant?> {
        val dates = items.associate { it.id to it.libraryNovel.novel.favoriteAt }

        repository.setFavoriteDates(dates.mapValues { null })
        items.forEach { it.libraryNovel.novel.removeCovers(repository.coverCache) }

        return dates
    }

    /** Whether one of [items] has chapters downloaded, which the member may delete once it left the library. */
    fun hasDownloads(items: List<LibraryItem>): Boolean = items.any { it.downloadCount > 0 }

    suspend fun deleteDownloads(items: List<LibraryItem>) {
        items.forEach { repository.downloads.deleteNovel(it.libraryNovel.novel) }
    }

    suspend fun restore(dates: Map<Long, Instant?>) {
        repository.setFavoriteDates(dates)
    }

    /** Adds the novels to [addCategories] and takes them out of [removeCategories], their other categories kept. */
    suspend fun setCategories(novels: List<LibraryItem>, addCategories: List<Long>, removeCategories: List<Long>) {
        novels.forEach { item ->
            val categoryIds = categoryIdsOf(item).subtract(removeCategories.toSet()).plus(addCategories).toList()

            repository.setCategories(item.id, categoryIds)
        }
    }

    /**
     * Mihon's preselection of the dialog that moves novels: a category every novel is in is checked, one only some
     * are in is left as it is, the others unchecked. The default category is never listed.
     */
    fun categoryChoices(novels: List<LibraryItem>, categories: List<Category>):
        List<CheckboxChoice<Category>> {
        val novelCategoryIds = novels.map { categoryIdsOf(it) }
        val common = novelCategoryIds.reduceOrNull { first, second -> first intersect second }.orEmpty()
        val mix = novelCategoryIds.flatten().toSet() - common

        return categories.filterNot { it.isSystemCategory }.map {
            when (it.id) {
                in common -> CheckboxChoice.State.Checked(it)
                in mix -> CheckboxChoice.TriState.Exclude(it)
                else -> CheckboxChoice.State.None(it)
            }
        }
    }

    // The library reports a novel in no category as being in the default one, whose id is 0
    private fun categoryIdsOf(item: LibraryItem): Set<Long> =
        item.libraryNovel.categories.filterTo(mutableSetOf()) { it != Category.UNCATEGORIZED_ID }
}

// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, toggleFavorite, showChangeCategoryDialog and
// moveMangaToCategoriesAndAddToLibrary of app/src/main/java/eu/kanade/tachiyomi/ui/manga/MangaViewModel.kt.
// Modified for Novel Realm: split out of the view model; a removal offers its undo, the app's rule for what can be
// taken back, rather than Mihon's question about the downloads; the heart drawn before its write when it asks nothing.
package com.novelrealm.mobile.feature.novel.favorite

import com.novelrealm.mobile.core.data.category.Category
import com.novelrealm.mobile.core.data.library.favorite.ToggleFavorite
import com.novelrealm.mobile.core.data.novel.DuplicateNovel
import com.novelrealm.mobile.core.data.novel.Novel
import com.novelrealm.mobile.core.data.novelpage.NovelEditRepository
import com.novelrealm.mobile.core.data.novelpage.NovelPageRepository
import com.novelrealm.mobile.core.preference.checkbox.CheckboxChoice
import com.novelrealm.mobile.core.preference.checkbox.mapAsCheckboxChoice
import com.novelrealm.mobile.core.ui.category.CategoryOption
import com.novelrealm.mobile.core.ui.category.DuplicateNovelCard
import com.novelrealm.mobile.core.ui.category.DuplicateSource
import kotlin.time.Clock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** A novel taken out of the library, and the categories it held, for the undo. */
data class RemovedNovel(val novel: Novel, val categoryIds: List<Long>)

/**
 * What the heart asks of the screen: the categories to choose, the duplicates to compare, the undo of a removal, and
 * the heart to draw before the novel's row says so, null once it does.
 */
internal class FavoriteEvents(
    val onAskCategories: (List<CheckboxChoice<CategoryOption>>) -> Unit,
    val onDuplicates: (List<DuplicateNovelCard>) -> Unit,
    val onRemoved: (RemovedNovel) -> Unit,
    val onShown: (favorite: Boolean?) -> Unit = {},
)

/**
 * Mihon's heart and categories of a novel: one write of the novel's row in or out of the library, the categories
 * asked only when the library has some and no default is set. The heart is drawn in the frame after the tap, before
 * its write, whenever it asks nothing: a removal, or an addition that has no duplicate and no category to choose.
 */
internal class NovelFavoriteActions(
    private val edits: NovelEditRepository,
    private val page: NovelPageRepository,
    private val scope: CoroutineScope,
    private val events: FavoriteEvents,
) {

    private var shown: Boolean? = null
    private var addingAsks: Boolean? = null
    private var asking: Job? = null

    /** The heart tapped on [row], as it shows: drawn at once when nothing is to ask, then written. */
    fun tap(row: Novel) {
        val showing = shown ?: row.favorite

        if (showing || addingAsks == false) show(!showing)

        toggle(row.shownInLibrary(showing))
    }

    /** The novel's row as read: a heart it now agrees with is drawn from it, and adding it is known to ask or not. */
    fun follow(row: Novel) {
        if (shown == row.favorite) show(null)

        asking?.cancel()
        addingAsks = null
        asking = if (row.favorite) null else scope.launch { addingAsks = edits.addingAsks(row) }
    }

    fun toggle(novel: Novel, checkDuplicate: Boolean = true) {
        scope.launch {
            val held = if (novel.favorite) edits.categoryIds(novel.id) else emptyList()

            val result = edits.toggleFavorite(novel, checkDuplicate)

            if (result.favorite() == null) show(null)

            when (result) {
                ToggleFavorite.Result.Added -> Unit
                ToggleFavorite.Result.Removed -> events.onRemoved(RemovedNovel(novel, held))
                is ToggleFavorite.Result.Duplicates -> events.onDuplicates(result.duplicates.map { it.card() })
                is ToggleFavorite.Result.AskCategories -> events.onAskCategories(result.selection.options())
            }
        }
    }

    private fun show(favorite: Boolean?) {
        shown = favorite
        events.onShown(favorite)
    }

    /** Mihon's long press of the heart: the categories of a novel already in the library. */
    fun editCategories(novel: Novel) {
        scope.launch { events.onAskCategories(edits.categoryChoices(novel.id).options()) }
    }

    /** The categories chosen: those of a novel in the library, or the novel added in them. */
    fun setCategories(novel: Novel, categoryIds: List<Long>) {
        scope.launch {
            if (novel.favorite) edits.setCategories(novel.id, categoryIds) else edits.addToLibrary(novel, categoryIds)
        }
    }

    fun undo(removed: RemovedNovel) {
        scope.launch { edits.addToLibrary(removed.novel, removed.categoryIds) }
    }

    private suspend fun DuplicateNovel.card(): DuplicateNovelCard {
        val site = page.site(novel).site

        return DuplicateNovelCard(novel.id, novel.title, novel.thumbnailUrl, novel.author, novel.artist, novel.status,
            chapterCount, DuplicateSource(site.name.orEmpty(), !site.stub))
    }
}

/** [this] as the heart shows it, in the library or out of it, before the row says so. */
internal fun Novel.shownInLibrary(favorite: Boolean): Novel = when {
    favorite == this.favorite -> this
    favorite -> copy(favoriteAt = Clock.System.now())
    else -> copy(favoriteAt = null)
}

private fun ToggleFavorite.Result.favorite(): Boolean? = when (this) {
    ToggleFavorite.Result.Added -> true
    ToggleFavorite.Result.Removed -> false
    else -> null
}

private fun List<CheckboxChoice<Category>>.options(): List<CheckboxChoice<CategoryOption>> {
    val checked = filterIsInstance<CheckboxChoice.State.Checked<Category>>().mapTo(HashSet()) { it.value.id }

    return map { CategoryOption(it.value.id, it.value.name) }.mapAsCheckboxChoice { it.id in checked }
}

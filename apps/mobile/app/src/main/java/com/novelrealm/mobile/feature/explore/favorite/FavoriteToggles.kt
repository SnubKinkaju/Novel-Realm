// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/tachiyomi/ui/browse/source/browse/
// BrowseSourceViewModel.kt (Dialog, setDialog, addFavorite) and the long press of BrowseSourceScreen.kt.
// Modified for Novel Realm: the dialogs are values of the screen's state; a removal asks nothing and the screen offers
// to undo it, as the app's rule for what can be undone; the migration from a duplicate opens the migration's search.
package com.novelrealm.mobile.feature.explore.favorite

import androidx.compose.runtime.Immutable
import com.novelrealm.mobile.core.data.category.Category
import com.novelrealm.mobile.core.data.novel.Novel
import com.novelrealm.mobile.core.data.source.browse.BrowseFavoriteRepository
import com.novelrealm.mobile.core.data.source.browse.DuplicateEntry
import com.novelrealm.mobile.core.data.source.browse.FavoriteOutcome
import com.novelrealm.mobile.core.preference.checkbox.CheckboxChoice
import com.novelrealm.mobile.core.ui.category.CategoryOption
import com.novelrealm.mobile.core.ui.category.DuplicateNovelCard
import com.novelrealm.mobile.core.ui.category.DuplicateSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** What the long press of a cover asks the member, Mihon's dialogs of a browse. */
sealed interface FavoriteQuestion {

    val novel: Novel

    /** Novels of the same title are in the library already. */
    data class Duplicates(override val novel: Novel, val duplicates: List<DuplicateNovelCard>) : FavoriteQuestion

    /** The categories [novel] joins the library in. */
    data class Categories(override val novel: Novel, val selection: List<CheckboxChoice<CategoryOption>>) :
        FavoriteQuestion
}

/** What the dialogs of a long press lead to, to what the screen does with them. */
@Immutable
data class FavoriteEvents(
    val onAddDuplicate: (FavoriteQuestion.Duplicates) -> Unit,
    val onChoose: (FavoriteQuestion.Categories, categoryIds: List<Long>) -> Unit,
    val onDismiss: () -> Unit,
    val onOpenNovel: (novelId: Long) -> Unit,
    val onMigrate: (fromNovelId: Long, toNovelId: Long) -> Unit,
    val onEditCategories: () -> Unit,
)

/** The question open, and the novel that just left the library, which the screen offers to put back. */
@Immutable
data class FavoritePrompt(val question: FavoriteQuestion? = null, val removed: Novel? = null)

/**
 * Mihon's long press of a cover: the novel joins the library or leaves it in one local write, before anything else
 * happens; [update] gives the screen's state what the press asks or tells.
 */
class FavoriteToggles(
    private val repository: BrowseFavoriteRepository,
    private val scope: CoroutineScope,
    private val update: ((FavoritePrompt) -> FavoritePrompt) -> Unit,
) {

    fun hold(novel: Novel) = press { repository.toggle(novel) }

    fun addDuplicate(question: FavoriteQuestion.Duplicates) = press { repository.addDuplicate(question.novel) }

    fun choose(question: FavoriteQuestion.Categories, categoryIds: List<Long>) {
        update { it.copy(question = null) }
        scope.launch { repository.addTo(question.novel, categoryIds) }
    }

    fun dismiss() = update { it.copy(question = null) }

    fun undo(removed: Novel) {
        update { it.copy(removed = null) }
        scope.launch { repository.undoRemoval(removed) }
    }

    fun removalShown() = update { it.copy(removed = null) }

    private fun press(toggle: suspend () -> FavoriteOutcome) {
        update { it.copy(question = null) }

        scope.launch {
            when (val outcome = toggle()) {
                FavoriteOutcome.Added -> Unit
                is FavoriteOutcome.Removed -> update { it.copy(removed = outcome.novel) }
                is FavoriteOutcome.Duplicates -> update { prompt ->
                    prompt.copy(question = FavoriteQuestion.Duplicates(outcome.novel, outcome.duplicates.map(::card)))
                }
                is FavoriteOutcome.AskCategories -> update { prompt ->
                    prompt.copy(question = FavoriteQuestion.Categories(outcome.novel, outcome.selection.options()))
                }
            }
        }
    }
}

private fun card(entry: DuplicateEntry): DuplicateNovelCard = with(entry.duplicate.novel) {
    DuplicateNovelCard(id, title, thumbnailUrl, author, artist, status, entry.duplicate.chapterCount,
        DuplicateSource(entry.sourceName, entry.installed))
}

private fun List<CheckboxChoice<Category>>.options(): List<CheckboxChoice<CategoryOption>> = map { choice ->
    val option = CategoryOption(choice.value.id, choice.value.name)

    when (choice) {
        is CheckboxChoice.State.Checked -> CheckboxChoice.State.Checked(option)
        is CheckboxChoice.State.None -> CheckboxChoice.State.None(option)
        is CheckboxChoice.TriState.Include -> CheckboxChoice.TriState.Include(option)
        is CheckboxChoice.TriState.Exclude -> CheckboxChoice.TriState.Exclude(option)
        is CheckboxChoice.TriState.None -> CheckboxChoice.TriState.None(option)
    }
}

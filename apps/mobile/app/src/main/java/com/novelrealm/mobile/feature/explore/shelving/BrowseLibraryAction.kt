package com.novelrealm.mobile.feature.explore.shelving

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import com.novelrealm.mobile.core.data.sheetreport.KnownNovel
import com.novelrealm.mobile.core.data.sheetreport.ShelfChoices
import com.novelrealm.mobile.core.data.sheetreport.SourcePage
import com.novelrealm.mobile.core.data.source.novel.SNovel
import com.novelrealm.mobile.core.designsystem.notice.NrNotice
import com.novelrealm.mobile.core.designsystem.notice.NrNoticeQueue
import com.novelrealm.mobile.core.designsystem.notice.NrNoticeResult

/** The shelves to choose from for the [novel] at [page], held to be added. */
internal data class ShelfPicker(val page: SourcePage, val novel: SNovel, val choices: ShelfChoices,
    val saving: Boolean = false)

/**
 * The library seen from a browse: the novels of the library by the server's [ids], what the server [known] of the
 * novels shown, those being added or removed, [busy], and the shelves to choose from.
 */
internal data class BrowseLibraryUiState(
    val ids: Set<Long> = emptySet(),
    val known: Map<SourcePage, KnownNovel> = emptyMap(),
    val busy: Set<SourcePage> = emptySet(),
    val picker: ShelfPicker? = null,
    val notices: List<NrNotice> = emptyList(),
)

internal sealed interface BrowseLibraryAction {
    data object Refresh : BrowseLibraryAction

    /** The novels a browse shows, which the server is asked about. */
    data class LookUp(val pages: List<SourcePage>) : BrowseLibraryAction

    /** Mihon's long press: the novel is added to the library, or removed when in it. */
    data class Hold(val page: SourcePage, val novel: SNovel) : BrowseLibraryAction

    data class Choose(val shelves: List<Long>) : BrowseLibraryAction
    data object Dismiss : BrowseLibraryAction
    data class Finish(val key: String) : BrowseLibraryAction
}

/** What a cover shows of the library: what the server [known] of its novel, its place in it, a long press under way. */
@Immutable
internal data class CoverMembership(val known: KnownNovel? = null, val inLibrary: Boolean = false,
    val busy: Boolean = false)

/**
 * What a browse shows and does of the library: a novel's place in it, asking about novels, the long press. It reads
 * [state] where it shows, so that an answer of the server redraws the covers it changed and the snackbar only, as each
 * item of Mihon's browse collects its own manga.
 */
@Stable
internal class BrowseMembership(private val state: State<BrowseLibraryUiState>,
    val onAction: (BrowseLibraryAction) -> Unit) {
    private val finish: (String, NrNoticeResult) -> Unit = { id, _ -> onAction(BrowseLibraryAction.Finish(id)) }

    val notices: NrNoticeQueue get() = NrNoticeQueue(state.value.notices, finish)

    val picker: ShelfPicker? get() = state.value.picker

    fun cover(page: SourcePage): CoverMembership {
        val current = state.value
        val known = current.known[page]

        return CoverMembership(known, known?.let { it.novelId in current.ids } == true, page in current.busy)
    }
}

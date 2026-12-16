package com.novelrealm.mobile.feature.socialfeed.composertools

import com.novelrealm.mobile.core.data.communitypick.CommunityPickRepository
import com.novelrealm.mobile.core.data.passage.QuoteFilter
import com.novelrealm.mobile.core.data.passage.QuoteRepository
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.ui.error.toUiText
import com.novelrealm.mobile.feature.socialfeed.composer.ComposerSheet
import com.novelrealm.mobile.feature.socialfeed.composer.ComposerUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** The novels « Lus récemment » lists. */
private const val RECENT_NOVELS = 10

/**
 * The sheets of the composer, and what each lists once it opens: the quotes of the server, and the novels and the
 * chapters of the phone (decision D13), its library, History and every novel opened.
 */
internal class ComposerPickers(
    private val scope: CoroutineScope,
    private val picks: CommunityPickRepository,
    private val quotes: QuoteRepository,
    private val state: StateFlow<ComposerUiState>,
    private val update: ((ComposerUiState) -> ComposerUiState) -> Unit,
) {
    private var search: Job? = null

    fun open(sheet: ComposerSheet?) {
        update { it.copy(sheet = sheet) }

        when (sheet) {
            ComposerSheet.Cards -> loadQuotes()
            ComposerSheet.Book -> openBooks()
            ComposerSheet.Chapter -> loadChapters()
            else -> Unit
        }
    }

    fun searchNovels(query: String, wait: Long) {
        search?.cancel()
        search = scope.launch {
            delay(wait)

            val novels = picks.novels(query)

            update { it.copy(novels = novels) }
        }
    }

    private fun openBooks() {
        update { it.copy(query = "") }
        scope.launch {
            val novels = picks.novels("")

            update { it.copy(novels = novels, recent = novels.filter { n -> n.readAt != null }.take(RECENT_NOVELS)) }
        }
    }

    private fun loadChapters() {
        val novelId = state.value.draft.book?.localNovelId?.takeIf { it > 0 } ?: return

        update { it.copy(chapters = null) }
        scope.launch {
            val chapters = picks.chapters(novelId)

            update { it.copy(chapters = chapters) }
        }
    }

    /** The member's quotes not published yet, of the novel already named if the server knows it. */
    private fun loadQuotes() {
        scope.launch {
            val novel = state.value.draft.book?.serverNovelId.takeIf { state.value.draft.card == null }

            when (val result = quotes.list(QuoteFilter(novelId = novel), 0)) {
                is ApiResult.Success -> update { page ->
                    page.copy(quotes = result.data.content.filter { it.publishedPostId == null })
                }
                is ApiResult.Error -> update { it.copy(quotes = emptyList(), message = result.toUiText()) }
            }
        }
    }
}

package com.novelrealm.mobile.feature.socialfeed.composertools

import com.novelrealm.mobile.core.ui.error.toUiText
import com.novelrealm.mobile.core.data.composer.ComposerReadingRepository
import com.novelrealm.mobile.core.data.composer.ComposerRepository
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.R
import com.novelrealm.mobile.feature.socialfeed.composer.ComposerSheet
import com.novelrealm.mobile.feature.socialfeed.composer.ComposerUiState
import com.novelrealm.mobile.feature.socialfeed.composer.recentReads
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

private const val RECENT_NOVELS = 6

/** The sheets of the composer, and what each lists once it opens: the quotes, the novels or the chapters. */
internal class ComposerPickers(
    private val scope: CoroutineScope,
    private val composer: ComposerRepository,
    private val reading: ComposerReadingRepository,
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

            (composer.novels(query) as? ApiResult.Success)?.let { result ->
                update { it.copy(novels = result.data) }
            }
        }
    }

    /** The sheet opens on the novels read last; the library waits behind them for a member without history. */
    private fun openBooks() {
        val reopened = state.value.query.isNotEmpty()

        update { it.copy(query = "") }

        if (state.value.novels.isEmpty() || reopened) searchNovels("", 0)

        if (state.value.recent != null) return

        scope.launch {
            val history = (reading.recentReadings() as? ApiResult.Success)?.data?.content.orEmpty()

            update { it.copy(recent = recentReads(history, RECENT_NOVELS)) }
        }
    }

    private fun loadChapters() {
        val novel = state.value.draft.book?.novelId ?: return

        update { it.copy(chapters = null) }
        scope.launch {
            val chapters = reading.orderedChapters(novel)

            update {
                it.copy(chapters = chapters.orEmpty(), message = UiText.Resource(
                    R.string.feed_chapter_load_failed_message,
                ).takeIf {
                    chapters == null
                })
            }
        }
    }

    /** The member's quotes not published yet, of the novel already named if there is one. */
    private fun loadQuotes() {
        scope.launch {
            val novel = state.value.draft.book?.novelId.takeIf { state.value.draft.card == null }

            when (val result = reading.quotes(novel)) {
                is ApiResult.Success -> update { page ->
                    page.copy(quotes = result.data.content.filter { it.publishedPostId == null })
                }
                is ApiResult.Error -> update { it.copy(quotes = emptyList(), message = result.toUiText()) }
            }
        }
    }
}

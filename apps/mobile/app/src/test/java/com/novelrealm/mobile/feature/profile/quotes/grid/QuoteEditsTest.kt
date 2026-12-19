package com.novelrealm.mobile.feature.profile.quotes.grid

import com.novelrealm.client.model.CreateQuoteRequest
import com.novelrealm.mobile.core.data.composer.ComposerRepository
import com.novelrealm.mobile.core.data.composer.PostDraftStore
import com.novelrealm.mobile.core.data.outbox.OutboxServers
import com.novelrealm.mobile.core.data.outbox.PostOutboxRepository
import com.novelrealm.mobile.core.data.passage.CardPassage
import com.novelrealm.mobile.core.data.passage.FakeQuoteApi
import com.novelrealm.mobile.core.data.passage.QuoteRepository
import com.novelrealm.mobile.core.data.passage.quote
import com.novelrealm.mobile.core.data.profile.ProfileContentRepository
import com.novelrealm.mobile.core.data.publication.SocialPublicationRepository
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.feature.profile.paging.ProfilePager
import com.novelrealm.mobile.feature.profile.paging.ProfileSlice
import com.novelrealm.mobile.feature.profile.quotes.panel.ProfileQuotesUiState
import com.novelrealm.mobile.feature.profile.quotes.panel.QuoteTile
import com.novelrealm.mobile.testing.unusedApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class QuoteEditsTest {
    @get:Rule val folder = TemporaryFolder()

    private val deleted = mutableListOf<Long>()
    private val api = FakeQuoteApi().apply { onDelete = { deleted += it } }
    private val quotes = QuoteRepository(api, unusedApi())
    private var reads = 0
    private val tile = QuoteTile(9, CardPassage("Le monde se tait.", 3, "Shadow Slave", null, 9, "Wishful Thinking"),
        quoteId = 9, postId = null, saved = true)
    private val scope = CoroutineScope(Job() + UnconfinedTestDispatcher())
    private val local = MutableStateFlow(ProfileQuotesUiState(owner = true))

    private fun edits(): QuoteEdits {
        val publications = SocialPublicationRepository(unusedApi(), unusedApi(), unusedApi(), unusedApi(), unusedApi())
        val outbox = PostOutboxRepository(scope, PostDraftStore(folder.root, { null }, "outbox"),
            OutboxServers(ComposerRepository(unusedApi(), unusedApi()), publications))
        val content = ProfileContentRepository(unusedApi(), publications, unusedApi(), unusedApi(), unusedApi(), outbox)
        val pager = ProfilePager(scope, QuoteTile::id) {
            reads++
            ApiResult.Success(ProfileSlice(listOf(tile), null))
        }

        pager.load(true)

        return QuoteEdits(scope, content, quotes,
            QuoteGrid(local, { change -> local.update(change) }, pager, pager))
    }

    @Test
    fun aDeletionStillUndoableIsSentWhenTheProfileLeaves() {
        val edits = edits()

        edits.remove(listOf(tile))
        assertEquals(listOf(tile), local.value.removals.map { it.key })
        assertEquals(emptyList<Long>(), deleted)

        scope.cancel()

        assertEquals(listOf(9L), deleted)
    }

    @Test
    fun undoingWithdrawalKeepsThePublicationAndItsPrivateQuote() {
        val edits = edits()
        val published = tile.copy(postId = 82)

        edits.withdraw(listOf(published))

        val pending = local.value.removals.single()
        edits.resolve(pending.notice.id, undo = true)
        scope.cancel()

        assertEquals(published, pending.key)
        assertEquals(emptyList<Long>(), deleted)
        assertEquals(emptyList<QuoteTile>(), local.value.removals.map { it.key })
    }

    @Test
    fun annulerKeepsTheQuoteAndSendsNothing() {
        val edits = edits()

        edits.remove(listOf(tile))
        edits.resolve(local.value.removals.single().notice.id, undo = true)
        scope.cancel()

        assertEquals(emptyList<Long>(), deleted)
        assertEquals(emptyList<QuoteTile>(), local.value.removals.map { it.key })
    }

    @Test
    fun aQuoteKeptFromAChapterReadsTheSavedQuotesAgainAndPrintsItsTilesAnew() = runTest {
        val reprinted = mutableListOf<Long>()
        val edits = edits()

        edits.follow { reprinted += it }
        api.onCreate = { chapterId, _ -> quote(10, 3, chapterId) }
        quotes.create(9, CreateQuoteRequest(blockIndex = 0, endOffset = 4, startOffset = 0))

        assertEquals(2, reads)
        assertEquals(listOf(10L), reprinted)
        scope.cancel()
    }
}

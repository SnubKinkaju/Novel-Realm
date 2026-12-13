package com.novelrealm.mobile.feature.socialfeed.composer

import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.text.UiText
import androidx.lifecycle.SavedStateHandle
import com.novelrealm.client.api.ComposerApi
import com.novelrealm.client.api.HistoryApi
import com.novelrealm.client.api.SocialPublicationApi
import com.novelrealm.client.model.AnchorNovelResponse
import com.novelrealm.client.model.ComposerContextResponse
import com.novelrealm.client.model.CreateSocialPostRequest
import com.novelrealm.client.model.HistoryEntryResponse
import com.novelrealm.client.model.PageResponseHistoryEntryResponse
import com.novelrealm.client.model.SocialPostResponse
import com.novelrealm.client.model.SuggestedChapter
import com.novelrealm.mobile.core.data.catalog.ChapterRepository
import com.novelrealm.mobile.core.data.catalog.FakeChapterApi
import com.novelrealm.mobile.core.data.catalog.chapterResponse
import com.novelrealm.mobile.core.data.composer.ComposerReadingRepository
import com.novelrealm.mobile.core.data.composer.ComposerRepository
import com.novelrealm.mobile.core.data.composer.PostDraft
import com.novelrealm.mobile.core.data.composer.PostDraftStore
import com.novelrealm.mobile.core.data.outbox.OutboxServers
import com.novelrealm.mobile.core.data.outbox.PostOutboxRepository
import com.novelrealm.mobile.core.data.passage.QuoteRepository
import com.novelrealm.mobile.core.data.publication.SocialPublicationRepository
import com.novelrealm.mobile.core.data.publication.socialPost
import com.novelrealm.mobile.core.data.reading.HistoryRepository
import com.novelrealm.mobile.feature.socialfeed.composertools.AudienceLine
import com.novelrealm.mobile.testing.MainDispatcherRule
import com.novelrealm.mobile.testing.unusedApi
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ComposerViewModelTest {
    @get:Rule
    val dispatcher = MainDispatcherRule()

    @get:Rule
    val folder = TemporaryFolder()

    private val shadow = read(novel = 5, chapter = 3, title = "Shadow Slave", at = "2026-12-05T10:00:00Z")
    private val tides = read(novel = 3, chapter = 9, title = "Les Marées d'Ardent", at = "2026-12-06T10:00:00Z")
    private val found = AnchorNovelResponse("Auteur", 400, 40, null, 7, "Kill the Sun")
    private val queries = mutableListOf<String?>()

    private var offline = false
    private var gate: CompletableDeferred<Unit>? = null

    /** The words of each post the server received, in the order they arrived. */
    private val received = mutableListOf<String?>()

    private val publication = object : SocialPublicationApi by unusedApi<SocialPublicationApi>() {
        override suspend fun publish(idempotencyKey: String, createSocialPostRequest: CreateSocialPostRequest):
            SocialPostResponse {
            gate?.await()
            received += createSocialPostRequest.text

            if (offline) throw IOException("offline")

            return socialPost(received.size.toLong(), text = createSocialPostRequest.text)
        }
    }

    private val outbox by lazy {
        PostOutboxRepository(CoroutineScope(dispatcher.dispatcher), PostDraftStore(folder.root, { "A" }, "outbox"),
            OutboxServers(ComposerRepository(unusedApi(), unusedApi()),
                SocialPublicationRepository(unusedApi(), unusedApi(), publication, unusedApi(), unusedApi())))
    }

    private val kept by lazy { PostDraftStore(folder.root, { "A" }, "draft") }

    @Test
    fun aPostPublishedWhileAnotherIsOnItsWayWaitsItsTurnAndBothReachTheServer() {
        gate = CompletableDeferred()

        val first = model()
        first.onAction(ComposerAction.Write("Premier"))
        first.onAction(ComposerAction.Publish)

        val second = model()
        second.onAction(ComposerAction.Write("Second"))
        second.onAction(ComposerAction.Publish)

        val closed = second.uiState.value.closed
        gate?.complete(Unit)

        assertTrue(closed)
        assertEquals(listOf("Premier", "Second"), received)
        assertNull(kept.load())
    }

    @Test
    fun aTapOnAFailedPostOpensItAndLeavingKeepsItInItsRowBesideTheKeptDraft() {
        offline = true

        val failed = PostDraft(text = "Échoué")
        outbox.send(failed)
        kept.save(PostDraft(text = "Brouillon"))

        val model = model(ComposerRoute(outboxKey = failed.key))
        val opened = model.uiState.value.draft
        model.onAction(ComposerAction.Write("Échoué, corrigé"))
        model.onAction(ComposerAction.Save)

        assertEquals(failed, opened)
        assertEquals(listOf(failed.copy(text = "Échoué, corrigé")), outbox.posts.value.map { it.draft })
        assertEquals("Brouillon", kept.load()?.text)
    }

    @Test
    fun opensWithNothingLinkedThoughTheServerSuggestsTheChapterReadLast() {
        val model = model()

        assertTrue(model.uiState.value.loaded)
        assertNull(model.uiState.value.draft.book)
        assertNull(model.uiState.value.bookCard)
        assertNull(model.uiState.value.audience)
    }

    @Test
    fun theSheetListsEachNovelReadLastOnceAndATapLinksItAtTheChapterReadLast() {
        val model = model()

        model.onAction(ComposerAction.Open(ComposerSheet.Book))

        val listed = model.uiState.value
        model.onAction(ComposerAction.PickRecent(tides))

        assertEquals(listOf(tides, shadow), listed.recent)

        val number = UiText.Resource(R.string.common_chapter_number_short, listOf(9))

        assertNull(listed.linkable)
        assertNull(model.uiState.value.sheet)
        assertEquals(UiText.Resource(R.string.ui_chapter_title_label, listOf(number, "Le chapitre 9")),
            model.uiState.value.bookCard?.line)
        assertEquals(AudienceLine(UiText.Resource(R.string.feed_spoiler_chapter_audience, listOf(9))),
            model.uiState.value.audience)
    }

    @Test
    fun aSearchListsTheNovelsFoundAndATapLinksTheFurthestChapterRead() {
        val model = model()
        model.onAction(ComposerAction.Open(ComposerSheet.Book))

        model.onAction(ComposerAction.SearchNovels("kill"))
        dispatcher.dispatcher.scheduler.advanceUntilIdle()

        val searched = model.uiState.value
        model.onAction(ComposerAction.PickBook(found))

        assertEquals(listOf(null, "kill"), queries)
        assertEquals(listOf(found), searched.linkable)
        assertEquals(400L, model.uiState.value.draft.book?.chapterId)
        assertEquals(UiText.Resource(R.string.common_chapter_number_short, listOf(40)),
            model.uiState.value.bookCard?.line)
    }

    @Test
    fun theChapterSheetChangesTheChapterOrWidensThePostToTheWholeNovel() {
        val model = model()
        model.onAction(ComposerAction.PickRecent(tides))

        model.onAction(ComposerAction.Open(ComposerSheet.Chapter))

        val chapters = model.uiState.value.chapters.orEmpty()
        model.onAction(ComposerAction.PickChapter(chapters[1]))

        val second = model.uiState.value.bookCard?.line
        model.onAction(ComposerAction.PickChapter(null))

        val number = UiText.Resource(R.string.common_chapter_number_short, listOf(2))

        assertEquals(listOf(1, 2, 3), chapters.map { it.chapterNumber })
        assertEquals(UiText.Resource(R.string.ui_chapter_title_label, listOf(number, "L'aube")), second)
        assertEquals(UiText.Resource(R.string.ui_chapter_whole_novel_label), model.uiState.value.bookCard?.line)
        assertNull(model.uiState.value.audience)
        assertNull(model.uiState.value.draft.request().chapterId)
    }

    @Test
    fun theSpoilerToggleDeclaresThePostAndSaysItIsHiddenFromEveryone() {
        val model = model()
        model.onAction(ComposerAction.Write("Le phare était la clé"))

        model.onAction(ComposerAction.ToggleSpoiler)

        val declared = model.uiState.value
        model.onAction(ComposerAction.ToggleSpoiler)

        assertEquals(true, declared.draft.request().spoiler)
        assertEquals(true, declared.audience?.declared)
        assertNull(model.uiState.value.draft.request().spoiler)
        assertNull(model.uiState.value.audience)
    }

    private fun model(route: ComposerRoute = ComposerRoute()): ComposerViewModel {
        val composer = object : ComposerApi by unusedApi<ComposerApi>() {
            override suspend fun context() = ComposerContextResponse(
                SuggestedChapter(90, 9, null, 3, "Les Marées d'Ardent"), null, true, null, true)

            override suspend fun novels(q: String?): List<AnchorNovelResponse> {
                queries += q

                return if (q == null) emptyList() else listOf(found)
            }
        }

        val history = object : HistoryApi by unusedApi<HistoryApi>() {
            override suspend fun list(novelId: Long?, sort: String?, page: Int?, size: Int?, latest: Boolean?) =
                PageResponseHistoryEntryResponse(listOf(tides, tides.copy(chapterId = 80, chapterNumber = 8), shadow),
                    page ?: 0, size ?: 0, 3, 1)
        }

        val chapters = FakeChapterApi().apply {
            onFindAllByNovel = { novel ->
                listOf(chapterResponse(31, novel, 3), chapterResponse(11, novel, 1),
                    chapterResponse(21, novel, 2, "L'aube"))
            }
        }

        val repository = ComposerRepository(composer, unusedApi())
        val reading = ComposerReadingRepository(QuoteRepository(unusedApi(), unusedApi()), HistoryRepository(history),
            ChapterRepository(chapters))

        val saved = SavedStateHandle(mapOf(ComposerRoute::outboxKey.name to route.outboxKey))

        return ComposerViewModel(saved, repository, kept, outbox, reading)
    }

    private fun read(novel: Long, chapter: Int, title: String, at: String) = HistoryEntryResponse(
        chapterId = novel * 100 + chapter, chapterNumber = chapter, chapterTitle = "Le chapitre $chapter",
        novelCoverImageUrl = null, novelId = novel, novelTitle = title, read = true, readAt = at, scrollPosition = 0)
}

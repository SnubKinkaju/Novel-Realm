package com.novelrealm.mobile.feature.socialfeed.composer

import androidx.lifecycle.SavedStateHandle
import com.novelrealm.client.api.ComposerApi
import com.novelrealm.client.api.HistoryApi
import com.novelrealm.client.model.AnchorNovelResponse
import com.novelrealm.client.model.ComposerContextResponse
import com.novelrealm.client.model.HistoryEntryResponse
import com.novelrealm.client.model.PageResponseHistoryEntryResponse
import com.novelrealm.client.model.SuggestedChapter
import com.novelrealm.mobile.core.data.catalog.ChapterRepository
import com.novelrealm.mobile.core.data.catalog.FakeChapterApi
import com.novelrealm.mobile.core.data.catalog.chapterResponse
import com.novelrealm.mobile.core.data.composer.ComposerReadingRepository
import com.novelrealm.mobile.core.data.composer.ComposerRepository
import com.novelrealm.mobile.core.data.composer.OutboxServers
import com.novelrealm.mobile.core.data.composer.PostDraftStore
import com.novelrealm.mobile.core.data.composer.PostOutboxRepository
import com.novelrealm.mobile.core.data.passage.QuoteRepository
import com.novelrealm.mobile.core.data.publication.SocialPublicationRepository
import com.novelrealm.mobile.core.data.reading.HistoryRepository
import com.novelrealm.mobile.feature.socialfeed.composertools.AudienceLine
import com.novelrealm.mobile.testing.MainDispatcherRule
import com.novelrealm.mobile.testing.unusedApi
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
        assertNull(listed.linkable)
        assertNull(model.uiState.value.sheet)
        assertEquals("Ch. 9 · Le chapitre 9", model.uiState.value.bookCard?.line)
        assertEquals(AudienceLine("Masqué pour ceux qui n’ont pas lu le ch. 9"), model.uiState.value.audience)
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
        assertEquals("Ch. 40", model.uiState.value.bookCard?.line)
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

        assertEquals(listOf(1, 2, 3), chapters.map { it.chapterNumber })
        assertEquals("Ch. 2 · L'aube", second)
        assertEquals("Roman entier", model.uiState.value.bookCard?.line)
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

    private fun model(): ComposerViewModel {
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
        val publications = SocialPublicationRepository(unusedApi(), unusedApi(), unusedApi(), unusedApi(), unusedApi(),
            CoroutineScope(dispatcher.dispatcher))
        val outbox = PostOutboxRepository(CoroutineScope(dispatcher.dispatcher),
            PostDraftStore(folder.root, { null }, "outbox"), OutboxServers(repository, publications))
        val reading = ComposerReadingRepository(QuoteRepository(unusedApi(), unusedApi()), HistoryRepository(history),
            ChapterRepository(chapters))

        return ComposerViewModel(SavedStateHandle(), repository, PostDraftStore(folder.root, { null }, "draft"), outbox,
            reading)
    }

    private fun read(novel: Long, chapter: Int, title: String, at: String) = HistoryEntryResponse(
        chapterId = novel * 100 + chapter, chapterNumber = chapter, chapterTitle = "Le chapitre $chapter",
        novelCoverImageUrl = null, novelId = novel, novelTitle = title, read = true, readAt = at, scrollPosition = 0)
}

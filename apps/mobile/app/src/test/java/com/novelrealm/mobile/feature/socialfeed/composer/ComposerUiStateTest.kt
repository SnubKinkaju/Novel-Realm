package com.novelrealm.mobile.feature.socialfeed.composer

import com.novelrealm.client.model.AnchorNovelResponse
import com.novelrealm.client.model.ChapterResponse
import com.novelrealm.client.model.ComposerContextResponse
import com.novelrealm.client.model.HistoryEntryResponse
import com.novelrealm.client.model.SuggestedChapter
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.composer.DraftImage
import com.novelrealm.mobile.core.data.composer.PostDraft
import com.novelrealm.mobile.core.data.passage.CardPassage
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.feature.socialfeed.composertools.AudienceLine
import com.novelrealm.mobile.feature.socialfeed.composertools.foundLine
import com.novelrealm.mobile.feature.socialfeed.composertools.openingIndex
import com.novelrealm.mobile.feature.socialfeed.composertools.readLabel
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ComposerUiStateTest {
    private val passage = CardPassage("La mer montait.", 3, "Les Marées d'Ardent", null, 12, "La digue")
    private val novel = AnchorNovelResponse("Auteur", 40, 12, null, 3, "Les Marées d'Ardent")
    private val image = DraftImage("/tmp/a.jpg", 800, 600)
    private val read = HistoryEntryResponse(chapterId = 90, chapterNumber = 9, chapterTitle = "Le phare",
        novelCoverImageUrl = "/c.jpg", novelId = 3, novelTitle = "Les Marées d'Ardent", read = true,
        readAt = "2026-12-06T10:00:00Z", scrollPosition = 0)
    private val chapter = ChapterResponse(chapterNumber = 14, createdAt = "2026-12-01T00:00:00Z", id = 140, novelId = 3,
        title = "La tempête", editionId = 3, address = null, publishedAt = null)

    @Test
    fun aCardReplacesTheImagesAndHoldsTheBookToItsChapter() {
        val draft = PostDraft(text = "Quelle scène").withImages(listOf(image)).withCard(9, passage)

        assertEquals(emptyList<DraftImage>(), draft.images)
        assertEquals(12, draft.book?.veilingChapter)
        assertEquals(draft, draft.withBook(novel))
        assertEquals(draft, draft.withChapter(null))
        assertNull(ComposerUiState(draft).bookCard)
        assertEquals(14, draft.withoutCard().withChapter(chapter).book?.veilingChapter)
    }

    @Test
    fun theCardOfTheNovelNamesItsChapterOrTheWholeNovel() {
        val recent = PostDraft().withRecent(read)
        val card = ComposerUiState(recent).bookCard

        assertEquals("Les Marées d'Ardent", card?.title)
        assertEquals(
            UiText.Resource(R.string.ui_chapter_title_label,
                listOf(UiText.Resource(R.string.common_chapter_number_short, listOf(9)), "Le phare")), card?.line)
        assertEquals(
            UiText.Resource(R.string.ui_chapter_title_label,
                listOf(UiText.Resource(R.string.common_chapter_number_short, listOf(14)), "La tempête")),
                    ComposerUiState(recent.withChapter(chapter)).bookCard?.line)
        assertEquals(UiText.Resource(R.string.ui_chapter_whole_novel_label),
            ComposerUiState(recent.withChapter(null)).bookCard?.line)
        assertEquals(UiText.Resource(R.string.common_chapter_number_short, listOf(12)),
            ComposerUiState(PostDraft().withBook(novel)).bookCard?.line)
        assertTrue(PostDraft().withBook(novel.copy(chapterId = null, chapterNumber = null)).book!!.wholeNovel)
    }

    @Test
    fun theRequestSendsTheChapterOnlyWhileItVeilsAndNeverABookWithACard() {
        val anchored = PostDraft(text = "  Enfin  ").withBook(novel).request()
        val whole = PostDraft(text = "Fini").withBook(novel).withChapter(null).request()
        val card = PostDraft().withCard(9, passage).request()
        val uploaded = PostDraft().withImages(listOf(image, image.copy(path = "/tmp/b.jpg", mediaId = 31))).request()

        assertEquals(listOf("Enfin", 3L, 40L), listOf(anchored.text, anchored.novelId, anchored.chapterId))
        assertEquals(listOf(3L, null), listOf(whole.novelId, whole.chapterId))
        assertEquals(listOf(9L, null, null), listOf(card.quoteId, card.novelId, card.text))
        assertEquals(listOf(31L), uploaded.media?.map { it.id })
    }

    @Test
    fun nothingIsLinkedUntilTheMemberPicksANovelAndOnlyADeclaredSpoilerSendsTheFlag() {
        val suggested = SuggestedChapter(40, 12, null, 3, "Les Marées d'Ardent")
        val state = ComposerUiState(context = ComposerContextResponse(suggested, null, true, null, true))
        val declared = PostDraft(text = "Le phare !", spoiler = true)

        assertNull(state.draft.book)
        assertNull(state.bookCard)
        assertNull(state.audience)
        assertEquals(true, declared.request().spoiler)
        assertNull(PostDraft(text = "Le phare !").request().spoiler)
    }

    @Test
    fun theToolsDimWhereTheyCannotApply() {
        val withCard = ComposerUiState(PostDraft().withCard(9, passage))
        val full = ComposerUiState(PostDraft().withImages(List(PostDraft.MAX_IMAGES) { image }))
        val one = ComposerUiState(PostDraft().withImages(listOf(image)))

        assertEquals(listOf(false, true, false), listOf(withCard.canAddImages, withCard.canAddCard, withCard.canAnchor))
        assertEquals(listOf(false, false, true), listOf(full.canAddImages, full.canAddCard, full.canAnchor))
        assertEquals(listOf(true, false, true), listOf(one.canAddImages, one.canAddCard, one.canAnchor))
    }

    @Test
    fun publishingWaitsForWordsOrAnAttachmentAndTheRules() {
        val accepted = ComposerContextResponse(null, null, true, null, true)

        assertFalse(ComposerUiState(context = accepted).canPublish)
        assertTrue(ComposerUiState(PostDraft(text = "Bonjour"), accepted).canPublish)
        assertFalse(ComposerUiState(PostDraft(text = "Bonjour"), accepted.copy(termsAccepted = false)).canPublish)
        assertFalse(ComposerUiState(PostDraft(text = "a".repeat(PostDraft.MAX_TEXT + 1)), accepted).canPublish)
    }

    @Test
    fun oneLineSaysWhoWillSeeThePost() {
        val chapterLinked = PostDraft().withRecent(read)

        assertEquals(AudienceLine(UiText.Resource(R.string.feed_spoiler_chapter_audience, listOf(9))),
            ComposerUiState(chapterLinked).audience)
        assertEquals(AudienceLine(UiText.Resource(R.string.feed_spoiler_chapter_audience, listOf(12))),
            ComposerUiState(PostDraft().withCard(9, passage)).audience)
        assertEquals(AudienceLine(UiText.Resource(R.string.feed_spoiler_audience), declared = true),
            ComposerUiState(chapterLinked.copy(spoiler = true)).audience)
        assertNull(ComposerUiState(chapterLinked.withChapter(null)).audience)
        assertNull(ComposerUiState(PostDraft(text = "Hm")).audience)
    }

    @Test
    fun theSheetListsTheNovelsReadLastOnceEachUntilTheMemberSearches() {
        val older = read.copy(chapterId = 80, chapterNumber = 8, readAt = "2026-12-05T10:00:00Z")
        val other = read.copy(novelId = 5, novelTitle = "Shadow Slave", chapterId = 30, chapterNumber = 3)
        val recent = recentReads(listOf(read, older, other), limit = 6)
        val listed = ComposerUiState(recent = recent, novels = listOf(novel))

        assertEquals(listOf(90L, 30L), recent.map { it.chapterId })
        assertNull(listed.linkable)
        assertEquals(listOf(novel), listed.copy(query = "mar").linkable)
        assertEquals(listOf(novel), listed.copy(recent = emptyList()).linkable)
        assertEquals(UiText.Resource(R.string.feed_novel_chapter_author_line, listOf(12, "Auteur")), foundLine(novel))
        assertNull(foundLine(novel.copy(author = null, chapterNumber = null)))
    }

    @Test
    fun aReadSaysWhenAndTheChapterListOpensOnTheChapterNamed() {
        val clock = Clock.fixed(Instant.parse("2026-12-06T12:00:00Z"), ZoneOffset.UTC)
        val chapters = List(10) { chapter.copy(id = it.toLong(), chapterNumber = it + 1) }

        val dateFormat = DateTimeFormatter.ofPattern("d MMM", Locale.FRANCE)

        assertEquals(
            UiText.Resource(R.string.ui_read_relative_label,
                listOf(UiText.Plural(R.plurals.ui_date_relative_hour_count, 2))),
                    readLabel("2026-12-06T10:00:00Z", dateFormat, clock))
        assertEquals(UiText.Resource(R.string.ui_read_yesterday_label),
            readLabel("2026-12-05T08:00:00Z", dateFormat, clock))
        assertEquals(UiText.Resource(R.string.ui_read_date_label, listOf("2 déc.")),
            readLabel("2026-12-02T08:00:00Z", dateFormat, clock))
        assertEquals(6, openingIndex(chapters, current = 7))
        assertEquals(0, openingIndex(chapters, current = null))
    }
}

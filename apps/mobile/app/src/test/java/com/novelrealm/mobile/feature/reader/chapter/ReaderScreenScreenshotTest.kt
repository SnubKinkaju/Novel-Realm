package com.novelrealm.mobile.feature.reader.chapter

import androidx.compose.ui.test.hasText
import com.novelrealm.client.api.ReactionFrequencyApi
import com.novelrealm.client.model.FrequentReactionResponse
import com.novelrealm.client.model.GifAvailabilityResponse
import com.novelrealm.mobile.core.data.account.FakeProfileApi
import com.novelrealm.mobile.core.data.account.userRepository
import com.novelrealm.mobile.core.data.anchor.AnchorRepository
import com.novelrealm.mobile.core.data.anchor.FakeAnnotationAnchorApi
import com.novelrealm.mobile.core.data.chaptertext.ChapterText
import com.novelrealm.mobile.core.data.chaptertext.CommunityLink
import com.novelrealm.mobile.core.data.discussion.CommentRepository
import com.novelrealm.mobile.core.data.discussion.DiscussionComposerStore
import com.novelrealm.mobile.core.data.discussion.DiscussionUpdatesRepository
import com.novelrealm.mobile.core.data.discussion.FakeChapterCommentApi
import com.novelrealm.mobile.core.data.discussion.FakeChapterCommentFeedbackApi
import com.novelrealm.mobile.core.data.discussion.FakeGifApi
import com.novelrealm.mobile.core.data.discussion.GifRepository
import com.novelrealm.mobile.core.data.discussion.chapterComment
import com.novelrealm.mobile.core.data.discussion.chapterCommentPage
import com.novelrealm.mobile.core.data.discussion.signedInGifFavorites
import com.novelrealm.mobile.core.data.emoji.EmojiCatalogStore
import com.novelrealm.mobile.core.data.emoji.ReactionFrequencyStore
import com.novelrealm.mobile.core.data.emoji.ReactionPaletteRepository
import com.novelrealm.mobile.core.data.live.chapterLiveRepository
import com.novelrealm.mobile.core.data.notification.notificationRepository
import com.novelrealm.mobile.core.data.passage.FakePassageActivityApi
import com.novelrealm.mobile.core.data.passage.FakePassageCommentApi
import com.novelrealm.mobile.core.data.passage.FakeQuoteApi
import com.novelrealm.mobile.core.data.passage.PassageRepository
import com.novelrealm.mobile.core.data.passage.QuoteRepository
import com.novelrealm.mobile.core.database.networkChapter
import com.novelrealm.mobile.feature.reader.comment.discussion.ChapterCommentsViewModel
import com.novelrealm.mobile.feature.reader.comment.discussion.commentsKey
import com.novelrealm.mobile.feature.reader.page.Community
import com.novelrealm.mobile.feature.reader.page.NO_CHAPTER_ID
import com.novelrealm.mobile.feature.reader.passage.social.PassageSocialViewModel
import com.novelrealm.mobile.feature.reader.passage.text.passagesKey
import com.novelrealm.mobile.feature.reader.quote.creation.ChapterQuoteViewModel
import com.novelrealm.mobile.feature.reader.quote.creation.quotesKey
import com.novelrealm.mobile.feature.reader.reaction.ReactionPaletteViewModel
import com.novelrealm.mobile.feature.reader.reactors.ReactorsViewModel
import com.novelrealm.mobile.feature.reader.session.ChapterCommunity
import com.novelrealm.mobile.feature.reader.session.ViewerChapters
import com.novelrealm.mobile.testing.SCREENSHOT_DEVICE
import com.novelrealm.mobile.testing.SCREENSHOT_SDK
import com.novelrealm.mobile.testing.ScreenshotApplication
import com.novelrealm.mobile.testing.ScreenshotRule
import com.novelrealm.mobile.testing.unusedApi
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val NOVEL = 1L
private const val CHAPTER = 12L
private const val SERVER_CHAPTER = 512L

// The keys ReactionPalettePanel and ReactorsPanel ask their view models with.
private const val PALETTE = "reader-reaction-palette"
private const val REACTORS = "chapter-reactors"

/** A chapter in the reader, on the default paper and type: opening, read, and read near its discussion once linked. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_DEVICE, application = ScreenshotApplication::class)
class ReaderScreenScreenshotTest {
    @get:Rule val screenshots = ScreenshotRule()

    private val paragraphs = listOf(
        "La marée montait sur les quais d’Ardent quand Maëlle referma le registre du port.",
        "Depuis trois nuits, les lanternes de la tour s’éteignaient une à une, sans que personne ne les touche. Le " +
            "gardien jurait n’avoir rien vu, et les pêcheurs commençaient à éviter la passe nord.",
        "Elle descendit l’escalier de pierre, le registre sous le bras, et s’arrêta sur la dernière marche. Une " +
            "barque attendait, amarrée là où aucune barque n’aurait dû se trouver.",
        "« Vous arrivez tard », dit une voix depuis l’ombre du ponton.",
    )

    private val chapters = listOf("La passe nord", "Le retour", "Les lanternes").mapIndexed { index, title ->
        networkChapter(NOVEL, CHAPTER.toInt() - 1 + index).copy(id = CHAPTER - 1 + index, name = title)
    }

    private val comment = chapterComment(1, "Cette dernière phrase, j’en ai eu des frissons.").copy(
        createdAt = "2024-11-02T18:30:00Z", updatedAt = "2024-11-02T18:30:00Z", pseudo = "Yanis", userId = 3,
        likes = 4)

    private val read = ReaderUiState(
        route = ReaderRoute(CHAPTER),
        isLoading = false,
        chapter = ChapterText(CHAPTER, NOVEL, CHAPTER.toDouble(), chapters[1].name, paragraphs.joinToString("\n")),
        novel = ReaderNovel("Les Marées d’Ardent", "Inès Morvan", null),
        viewer = ViewerChapters(chapters[1], chapters[0], chapters[2], rank = 12, count = 40),
    )

    @Test
    fun aChapterOpensOnItsSkeletonUntilItsTextIsRead() {
        provideThePanels(NO_CHAPTER_ID)

        screenshots.capture("reader-skeleton") {
            ReaderContent(ReaderUiState(route = ReaderRoute(CHAPTER)), {})
        }
    }

    @Test
    fun aChapterReadsOnItsPaperWhileItsCommunityConnects() {
        provideThePanels(NO_CHAPTER_ID)

        screenshots.capture("reader", { screenshots.compose.onAllNodes(hasText(paragraphs.first()))
            .fetchSemanticsNodes().isNotEmpty() }) {
            ReaderContent(read, {})
        }
    }

    @Test
    fun aLinkedChapterShowsItsDiscussionUnderItsEnd() {
        provideThePanels(SERVER_CHAPTER)

        val linked = read.copy(community = ChapterCommunity(Community.READY,
            CommunityLink(serverChapterId = SERVER_CHAPTER, serverChapterNumber = CHAPTER, serverNovelId = NOVEL)))

        screenshots.capture("reader-comments", { screenshots.compose.onAllNodes(hasText("Yanis"))
            .fetchSemanticsNodes().isNotEmpty() }) {
            ReaderContent(linked, {})
        }
    }

    /** The view models of the panels over the text of the chapter [chapterId], each over fakes. */
    private fun provideThePanels(chapterId: Long) {
        val scope = CoroutineScope(Dispatchers.Main)
        val composer = DiscussionComposerStore(
            userRepository(FakeProfileApi().apply { onMe = { throw IOException("offline") } }),
            GifRepository(FakeGifApi().apply { onAvailability = { GifAvailabilityResponse(false) } }),
            scope,
            signedInGifFavorites(),
        )

        val updates = DiscussionUpdatesRepository(chapterLiveRepository(scope = scope), notificationRepository())
        val anchors = AnchorRepository(FakeAnnotationAnchorApi())
        val passages = PassageRepository(FakePassageActivityApi(), FakePassageCommentApi())
        val comments = CommentRepository(
            FakeChapterCommentApi().apply { onList = { _, _ -> chapterCommentPage(listOf(comment)) } },
            FakeChapterCommentFeedbackApi())

        screenshots.provide(ChapterQuoteViewModel::class.java,
            ChapterQuoteViewModel(chapterId, QuoteRepository(FakeQuoteApi(), unusedApi()), anchors),
            quotesKey(chapterId))
        screenshots.provide(PassageSocialViewModel::class.java, PassageSocialViewModel(chapterId, passages, updates,
            composer, anchors), passagesKey(chapterId))
        screenshots.provide(ChapterCommentsViewModel::class.java, ChapterCommentsViewModel(chapterId, comments,
            updates, composer), commentsKey(chapterId))
        screenshots.provide(ReactorsViewModel::class.java, ReactorsViewModel(comments, passages), REACTORS)

        val context = screenshots.compose.activity
        val frequencies = object : ReactionFrequencyApi {
            override suspend fun frequent(limit: Int?) = emptyList<FrequentReactionResponse>()
        }

        screenshots.provide(ReactionPaletteViewModel::class.java, ReactionPaletteViewModel(ReactionPaletteRepository(
            frequencies, EmojiCatalogStore(context, Dispatchers.Main), ReactionFrequencyStore(context))), PALETTE)
    }
}

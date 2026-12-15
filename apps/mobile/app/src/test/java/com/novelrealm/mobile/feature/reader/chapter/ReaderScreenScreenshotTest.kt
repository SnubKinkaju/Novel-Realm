package com.novelrealm.mobile.feature.reader.chapter

import androidx.compose.ui.test.hasText
import com.novelrealm.client.api.ReactionFrequencyApi
import com.novelrealm.client.model.FrequentReactionResponse
import com.novelrealm.client.model.GifAvailabilityResponse
import com.novelrealm.mobile.core.data.anchor.AnchorRepository
import com.novelrealm.mobile.core.data.anchor.FakeAnnotationAnchorApi
import com.novelrealm.mobile.core.data.account.FakeProfileApi
import com.novelrealm.mobile.core.data.account.userRepository
import com.novelrealm.mobile.core.data.catalog.chapterResponse
import com.novelrealm.mobile.core.data.catalog.novelDetailResponse
import com.novelrealm.mobile.core.data.chaptertext.chapterText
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
import com.novelrealm.mobile.feature.reader.comment.discussion.ChapterCommentsViewModel
import com.novelrealm.mobile.feature.reader.comment.discussion.commentsKey
import com.novelrealm.mobile.feature.reader.passage.social.PassageSocialViewModel
import com.novelrealm.mobile.feature.reader.passage.text.passagesKey
import com.novelrealm.mobile.feature.reader.quote.creation.ChapterQuoteViewModel
import com.novelrealm.mobile.feature.reader.quote.creation.quotesKey
import com.novelrealm.mobile.feature.reader.reaction.ReactionPaletteViewModel
import com.novelrealm.mobile.feature.reader.reactors.ReactorsViewModel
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

// The keys ReactionPalettePanel and ReactorsPanel ask their view models with.
private const val PALETTE = "reader-reaction-palette"
private const val REACTORS = "chapter-reactors"

/** A chapter open in the reader, on the default paper and type, with the start of its discussion below it. */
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
        chapterResponse(CHAPTER - 1 + index, NOVEL, (CHAPTER - 1 + index).toInt(), title)
    }

    private val comment = chapterComment(1, "Cette dernière phrase, j’en ai eu des frissons.").copy(
        createdAt = "2024-11-02T18:30:00Z", updatedAt = "2024-11-02T18:30:00Z", pseudo = "Yanis", userId = 3,
        likes = 4)

    @Test
    fun aChapterReadsOnItsPaperAboveItsDiscussion() {
        provideThePanels()

        val chapter = chapterText(chapters[1], paragraphs.joinToString("\n"))
        val state = ReaderUiState(route = ReaderRoute(NOVEL, CHAPTER), isLoading = false, chapter = chapter,
            book = novelDetailResponse(NOVEL, "Les Marées d’Ardent")).withChapters(chapters)

        screenshots.capture("reader", { screenshots.compose.onAllNodes(hasText(paragraphs.first()))
            .fetchSemanticsNodes().isNotEmpty() }) {
            ReaderContent(state, {})
        }
    }

    /** The view models of the panels over the text, each over fakes with nothing to show. */
    private fun provideThePanels() {
        val scope = CoroutineScope(Dispatchers.Main)
        val composer = DiscussionComposerStore(
            userRepository(FakeProfileApi().apply { onMe = { throw IOException("offline") } }),
            GifRepository(FakeGifApi().apply { onAvailability = { GifAvailabilityResponse(false) } }),
            scope,
            signedInGifFavorites(),
        )

        val updates = DiscussionUpdatesRepository(chapterLiveRepository(scope = scope), notificationRepository())

        val anchors = AnchorRepository(FakeAnnotationAnchorApi())
        screenshots.provide(ChapterQuoteViewModel::class.java,
            ChapterQuoteViewModel(CHAPTER, QuoteRepository(FakeQuoteApi(), unusedApi()), anchors), quotesKey(CHAPTER))
        val passages = PassageRepository(FakePassageActivityApi(), FakePassageCommentApi())
        val comments = CommentRepository(
            FakeChapterCommentApi().apply { onList = { _, _ -> chapterCommentPage(listOf(comment)) } },
            FakeChapterCommentFeedbackApi())

        screenshots.provide(PassageSocialViewModel::class.java, PassageSocialViewModel(CHAPTER, passages, updates,
            composer, anchors), passagesKey(CHAPTER))
        screenshots.provide(ChapterCommentsViewModel::class.java, ChapterCommentsViewModel(CHAPTER, comments, updates,
            composer), commentsKey(CHAPTER))

        screenshots.provide(ReactorsViewModel::class.java, ReactorsViewModel(comments, passages), REACTORS)

        val context = screenshots.compose.activity
        val frequencies = object : ReactionFrequencyApi {
            override suspend fun frequent(limit: Int?) = emptyList<FrequentReactionResponse>()
        }

        screenshots.provide(ReactionPaletteViewModel::class.java, ReactionPaletteViewModel(ReactionPaletteRepository(
            frequencies, EmojiCatalogStore(context, Dispatchers.Main), ReactionFrequencyStore(context))), PALETTE)
    }
}

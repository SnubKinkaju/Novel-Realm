package com.novelrealm.mobile.feature.reader.page

import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.feature.reader.chapter.ReaderAction
import com.novelrealm.mobile.feature.reader.quote.creation.ChapterQuoteAction
import com.novelrealm.mobile.feature.reader.quote.handles.SelectionHandleDiameter
import com.novelrealm.mobile.feature.reader.quote.selection.QuoteBoundary
import com.novelrealm.mobile.feature.reader.quote.selection.QuotePosition
import com.novelrealm.mobile.feature.reader.quote.selection.QuoteRange
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private val CommentMark = SemanticsMatcher("a comment mark") { node ->
    node.config.getOrElseNullable(SemanticsProperties.ContentDescription) { null }.orEmpty()
        .any { it.matches(Regex("\\d+ commentaires?")) }
}

/** The selection on the list of the reader: it scrolls with its handle, survives the list and a change of type. */
@RunWith(AndroidJUnit4::class)
class ChapterPageSelectionTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val reader = ReaderPageRobot(compose)
    private val density = Density(InstrumentationRegistry.getInstrumentation().targetContext)

    @Before
    fun signIn() = reader.signIn()

    @After
    fun resetType() = reader.resetType()

    @Test
    fun theEndHandleHeldAtTheBottomEdgeSelectsThreeScreensDown() {
        reader.saveReading(percent = 15)
        reader.open(target = emptyMap())

        val from = reader.fullyShown().first { reader.screen.blocks[it].length > 40 }
        val text = reader.screen.blocks[from]
        val lastWord = text.lastIndexOf(' ') + 1
        select(QuoteRange.inBlock(from, lastWord, text.length))

        val caret = checkNotNull(reader.main {
            reader.screen.quote.layout.caret(QuotePosition(from, text.length), QuoteBoundary.END)
                ?.translate(0f, -reader.page.shift)
        })

        val radius = with(density) { SelectionHandleDiameter.toPx() } / 2
        val knob = Offset(caret.center.x + radius, caret.bottom + radius)
        val grip = caret.center - knob
        val viewport = reader.main { reader.page.viewport }
        val edge = Offset(knob.x, viewport.bottom - 6f)
        val finger = reader.Finger()

        finger.down(knob)
        finger.glide(knob, edge, steps = 12)

        val scrolled = finger.holdWhileScrolling(edge, 3 * viewport.height)
        // Out of the edge the page stops, and the finger looks for the start of a paragraph to end on.
        val middle = Offset(edge.x, viewport.center.y)
        finger.glide(edge, middle, steps = 4)
        repeat(30) { reader.frame() }

        val target = reader.main {
            reader.page.shownBlocks.first { reader.onScreen(it).top > viewport.top + viewport.height * 0.35f }
        }

        val line = checkNotNull(reader.main { reader.page.textLayout(target) }).getLineBottom(0)
        val point = reader.main { reader.onScreen(target).topLeft } + Offset(2f, line / 2)
        finger.glide(middle, point - grip, steps = 15)
        repeat(12) { reader.frame() }
        finger.up(point - grip)
        repeat(30) { reader.frame() }

        val range = checkNotNull(reader.main { reader.screen.quote.range }) { "The selection was lost" }
        val firstWord = reader.screen.blocks[target].indexOf(' ').takeIf { it > 0 } ?: reader.screen.blocks[target].length
        assertEquals(QuotePosition(from, lastWord), range.start)
        assertEquals(target, range.end.block)
        assertTrue("end ${range.end.offset} past the first word $firstWord", range.end.offset in 1..firstWord + 1)
        assertTrue("scrolled $scrolled", scrolled >= 3 * viewport.height)
    }

    @Test
    fun aSelectionSurvivesAScrollThatTakesItsParagraphAway() {
        reader.saveReading(percent = 30)
        reader.open(target = emptyMap())

        val anchor = reader.fullyShown().first { reader.screen.blocks[it].length > 30 }
        val selected = QuoteRange.inBlock(anchor, 0, reader.screen.blocks[anchor].indexOf(' ').coerceAtLeast(1))
        select(selected)

        var swipes = 0

        while (anchor in reader.shownBlocks() && swipes++ < 8) reader.swipe(up = true)

        val away = anchor !in reader.shownBlocks()
        swipes = 0

        while (anchor !in reader.fullyShown() && swipes++ < 12) reader.swipe(up = false)

        val start = reader.main { reader.screen.quote.layout.caret(selected.start, QuoteBoundary.START) }
        val end = reader.main { reader.screen.quote.layout.caret(selected.end, QuoteBoundary.END) }
        val paragraph = reader.main { reader.bounds(anchor) }
        assertTrue("the paragraph still showed", away)
        assertEquals(selected, reader.main { reader.screen.quote.range })
        assertTrue("start caret $start outside $paragraph", start != null && paragraph.inflate(1f).contains(start.center))
        assertTrue("end caret $end outside $paragraph", end != null && paragraph.inflate(1f).contains(end.center))
    }

    @Test
    fun theQuoteTheLineOnTopAndTheCommentStayAfterTheTextGrows() {
        reader.open(target = mapOf("block" to reader.commentBlock))

        val block = reader.commentBlock
        val selected = QuoteRange.inBlock(block, 0, reader.screen.blocks[block].indexOf(' ').coerceAtLeast(1))
        assertTrue("no comment under paragraph $block", commentMarks().isNotEmpty())
        select(selected)

        val caretBefore = checkNotNull(reader.main { reader.screen.quote.layout.caret(selected.start, QuoteBoundary.START) })
        val anchorBefore = checkNotNull(reader.main { reader.page.topAnchor() })

        reader.act(ReaderAction.UpdatePreferences { it.copy(fontSize = 24) })
        reader.await("the larger text") { reader.main { reader.page.textLayout(block)?.layoutInput?.style?.fontSize == 24.sp } }
        repeat(75) { reader.frame() }

        val anchorAfter = checkNotNull(reader.main { reader.page.topAnchor() })
        val caretAfter = checkNotNull(reader.main { reader.screen.quote.layout.caret(selected.start, QuoteBoundary.START) })
        val paragraph = reader.main { reader.bounds(block) }
        assertEquals(selected, reader.main { reader.screen.quote.range })
        assertEquals(anchorBefore.block, anchorAfter.block)
        assertTrue("anchor moved by more than a line", abs(anchorAfter.offset - anchorBefore.offset) < 80)
        assertTrue("caret $caretAfter outside $paragraph", paragraph.inflate(1f).contains(caretAfter.center))
        assertTrue("caret did not grow", caretAfter.height > caretBefore.height)
        // The panel of a selection hides the text from accessibility: the mark is looked for once the selection is left.
        reader.main { reader.screen.quote.clear() }
        reader.await("the comment mark") { commentMarks().isNotEmpty() }
    }

    @Test
    fun goingToAPassageShowsItsTextUnderTheBarInTheFirstFrame() {
        val far = reader.farBlock
        reader.open(target = mapOf("block" to far))

        val topInset = with(density) { NrSize.bar.toPx() }
        val top = reader.main { reader.onScreen(far).top - reader.page.viewport.top }

        assertTrue("text top $top", abs(top - topInset) < 4f)
        reader.await("the highlight") { reader.main { reader.screen.focus.highlightedBlock == far } }
    }

    @Test
    fun theSliderGoesToAPlaceNeverComposed() {
        reader.open()

        val target = reader.main { reader.page.anchorAt(90).block }
        assertTrue(target !in reader.shownBlocks())

        runBlocking(Dispatchers.Main) { reader.screen.seek(0.9f) }
        reader.await("the paragraph at 90 %") { target in reader.shownBlocks() }
        assertEquals(90f, reader.main { reader.screen.percent }.toFloat(), 2f)
    }

    private fun select(range: QuoteRange) {
        reader.main { reader.screen.quote.onAction(ChapterQuoteAction.Select(range)) }
        reader.await("the selection") { reader.main { reader.screen.quote.active } }
        repeat(45) { reader.frame() }
    }

    private fun commentMarks() = compose.onAllNodes(CommentMark, useUnmergedTree = true).fetchSemanticsNodes()
}

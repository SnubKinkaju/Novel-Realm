package com.novelrealm.mobile.feature.reader.page

import android.os.SystemClock
import android.util.Log
import android.view.InputDevice
import android.view.MotionEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.novelrealm.mobile.core.data.chapteractivity.ChapterActivityRepository
import com.novelrealm.mobile.core.data.preferences.ReaderPreferences
import com.novelrealm.mobile.core.data.reading.ChapterActivityRepository as NovelMarks
import com.novelrealm.mobile.core.designsystem.theme.NovelRealmTheme
import com.novelrealm.mobile.di.AppContainerOwner
import com.novelrealm.mobile.feature.reader.chapter.ReaderAction
import com.novelrealm.mobile.feature.reader.chapter.ReaderContent
import com.novelrealm.mobile.feature.reader.chapter.ReaderViewModel
import kotlin.math.abs
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val TAG = "ChapterListTest"
private const val IDLE_MS = 300L
private const val IDLE_TIMEOUT_MS = 3_000L
private const val MAX_SCROLLS = 400

/** Where the list of the reader opens, and how accessibility services move through it. */
@RunWith(AndroidJUnit4::class)
class ChapterListTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val reader = ReaderPageRobot(compose)
    private val automation get() = InstrumentationRegistry.getInstrumentation().uiAutomation

    @Before
    fun signIn() = reader.signIn()

    @After
    fun resetType() = reader.resetType()

    @Test
    fun aSavedPositionOpensOnItsLineAndReadsBackUnchanged() {
        reader.saveReading(percent = 40)
        reader.open(target = emptyMap())

        assertEquals(40, reader.main { reader.screen.percent })
        assertEquals(reader.main { reader.page.anchorAt(40).block }, reader.main { reader.page.topAnchor()?.block })
    }

    @Test
    fun aPositionSavedAsAShareOfThePageOpensOnTheLineItEstimates() {
        reader.saveReading(percent = 50, inText = false)
        reader.open(target = emptyMap())

        val estimate = checkNotNull(reader.main { reader.page.pixelAnchor(50) })
        val top = checkNotNull(reader.main { reader.page.topAnchor() })
        val share = reader.main { reader.page.offsets.before(top).toFloat() / reader.page.offsets.total }

        Log.i(TAG, "pixel percent 50: estimate $estimate, top $top, share of the text $share")
        assertEquals(estimate.block, top.block)
        assertTrue("share of the text $share", share in 0.35f..0.65f)
    }

    @Test
    fun theDiscussionOpensInPlace() {
        reader.open(target = mapOf("openComments" to true))

        reader.await("the discussion") { reader.main { reader.page.discussionShown(reader.screen.discussionTop) } }
    }

    @Test
    fun theLineOnTopSurvivesTheRecreationOfTheScreen() {
        val restoration = StateRestorationTester(compose)
        reader.open(show = restoration::setContent)
        repeat(3) { reader.swipe(up = true) }

        val before = checkNotNull(reader.main { reader.page.topAnchor() })

        restoration.emulateSavedInstanceStateRestore()
        reader.awaitPage()

        val after = checkNotNull(reader.main { reader.page.topAnchor() })

        assertEquals(before.block, after.block)
        assertTrue("moved from $before to $after", abs(after.offset - before.offset) < 80)
    }

    /**
     * TalkBack reads on past the last paragraph on screen by scrolling the list forward: each scroll leads to the
     * paragraph after the last one shown, the reading position follows, and the end of the chapter comes.
     */
    @Test
    fun accessibilityScrollsReadTheChapterToItsEndWithoutSkippingAParagraph() {
        reader.open()

        val list = checkNotNull(scrollableList()) { "No scrollable list in the accessibility tree" }
        Log.i(TAG, "list node: ${list.className}, collection ${list.collectionInfo?.rowCount}")

        var scrolls = 0
        var percents = listOf(reader.main { reader.screen.percent })

        while (reader.main { reader.screen.percent } < 100 && scrolls++ < MAX_SCROLLS) {
            val before = reader.shownBlocks()
            assertTrue("no paragraph nodes", paragraphNodes().any { it in reader.screen.blocks })
            scroll(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)

            val after = reader.shownBlocks()
            assertTrue("skipped from $before to $after", after.isEmpty() || after.min() <= before.max() + 1)
            percents = percents + reader.main { reader.screen.percent }
        }

        Log.i(TAG, "accessibility scrolls: $scrolls, percents $percents")
        assertEquals(100, reader.main { reader.screen.percent })
        assertEquals(percents, percents.sorted())
        // A scroll that lands on the discussion keeps the position the text was left at, as a fling there does.
        assertTrue(reader.main { reader.screen.lastReadingPercent } >= percents.dropLast(1).last())
        scroll(AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD)
        assertTrue(reader.main { reader.screen.percent } < 100)
    }

    /** Scrolls the list as an accessibility service does, and waits until its animation ends. */
    private fun scroll(action: Int) {
        val shift = reader.main { reader.page.shift }

        check(checkNotNull(scrollableList()).performAction(action))
        reader.await("the scroll") { reader.main { reader.page.shift != shift && !reader.page.state.isScrollInProgress } }
    }

    private fun scrollableList(): AccessibilityNodeInfo? =
        nodes().firstOrNull { node ->
            node.collectionInfo != null && node.actionList.any { it.id == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD }
        }

    private fun paragraphNodes(): List<String> = nodes().mapNotNull { it.text?.toString() }

    private fun nodes(): List<AccessibilityNodeInfo> {
        val found = mutableListOf<AccessibilityNodeInfo>()

        fun collect(node: AccessibilityNodeInfo?) {
            node ?: return
            found += node

            for (child in 0 until node.childCount) collect(node.getChild(child))
        }

        automation.waitForIdle(IDLE_MS, IDLE_TIMEOUT_MS)
        collect(automation.rootInActiveWindow)

        return found
    }
}

private const val TIMEOUT_MS = 15_000L
private const val SETTLE_MS = 1_200L
private const val FRAME_MS = 16L
private const val SETTLE_FRAMES = 10
private const val HOLD_FRAMES = 4

/** A paragraph far enough down a long chapter that the page never composed it at the top. */
private const val FAR_BLOCK = 200

internal typealias ReaderRule = AndroidComposeTestRule<ActivityScenarioRule<ComponentActivity>, ComponentActivity>

/**
 * The real reader on a long chapter of the development API, for the tests of its list: the account, the novel, the
 * chapter, a paragraph with comments and one far down come from the instrumentation arguments `readerEmail`,
 * `readerPassword`, `readerNovel`, `readerChapter`, `readerCommentBlock` and `readerFarBlock`. Without an account the
 * tests are skipped, the API being local.
 */
internal class ReaderPageRobot(private val compose: ReaderRule) {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val arguments = InstrumentationRegistry.getArguments()
    private val container = (instrumentation.targetContext.applicationContext as AppContainerOwner).appContainer

    val novel: Long get() = checkNotNull(arguments.getString("readerNovel")).toLong()
    val chapter: Long get() = checkNotNull(arguments.getString("readerChapter")).toLong()
    val commentBlock: Int get() = arguments.getString("readerCommentBlock")?.toInt() ?: 0
    val farBlock: Int get() = arguments.getString("readerFarBlock")?.toInt() ?: FAR_BLOCK

    private var probed: ReaderScreenState? = null
    private var screenAction: ((ReaderAction) -> Unit)? = null

    val screen: ReaderScreenState get() = checkNotNull(probed) { "The page did not open" }
    val page: ChapterList get() = screen.page
    lateinit var viewModel: ReaderViewModel
        private set

    /** Signs in the account of the arguments, the reader in its default type, or skips the test without them. */
    fun signIn() = runBlocking {
        val email = arguments.getString("readerEmail")
        assumeTrue("No account of the development API given", email != null)

        if (!container.sessionStore.isAuthenticated.value) {
            container.authRepository.login(checkNotNull(email), checkNotNull(arguments.getString("readerPassword")))
        }

        container.preferencesStore.updateReader { ReaderPreferences.DEFAULT }
    }

    fun resetType() {
        container.preferencesStore.updateReader { ReaderPreferences.DEFAULT }
    }

    /** Saves [percent] as the reading position of the chapter, counted in text unless [inText] is false. */
    fun saveReading(percent: Int, inText: Boolean = true) = runBlocking {
        container.progressRepository.markRead(chapter, read = false)
        container.progressRepository.savePosition(chapter, percent)

        val positions = container.progressRepository.textPositions

        if (inText) positions.recordText(chapter, percent) else positions.forget(chapter)
    }

    /**
     * Opens the chapter as the route [target] asks, with [show] as the content of the activity, and waits until its
     * page shows and settles.
     */
    fun open(
        target: Map<String, Any> = mapOf("fromTop" to true),
        show: (@Composable () -> Unit) -> Unit = compose::setContent,
    ) {
        val handle = SavedStateHandle(mapOf("novelId" to novel, "chapterId" to chapter) + target)
        container.prepareReader()
        viewModel = ReaderViewModel(
            savedStateHandle = handle,
            chapterRepository = container.chapterRepository,
            marks = NovelMarks(container.progressRepository, container.favoriteRepository),
            preferencesStore = container.preferencesStore,
            chapterActivity = ChapterActivityRepository(container.notificationRepository, container.passageRepository,
                container.anchorRepository),
        )

        show { Reader() }
        awaitPage()
    }

    @Composable
    fun Reader() {
        val uiState by viewModel.uiState.collectAsState()

        NovelRealmTheme {
            ReaderContent(uiState, viewModel::onAction, probe = { state, action ->
                probed = state
                screenAction = action
            })
        }
    }

    fun awaitPage() {
        await("the page") {
            main {
                val shown = probed?.page?.shownBlocks.orEmpty()
                shown.isNotEmpty() && shown.all { page.textLayout(it) != null } && screen.percent >= 0
            }
        }

        repeat((SETTLE_MS / FRAME_MS).toInt()) { frame() }
    }

    /** Sends [action] as the screen does, the bars or the settings sheet. */
    fun act(action: ReaderAction) = main { checkNotNull(screenAction)(action) }

    fun shownBlocks(): List<Int> = main { page.shownBlocks }

    /** The blocks whose text shows whole on screen, clear of its edges. */
    fun fullyShown(): List<Int> = main {
        page.shownBlocks.filter {
            val bounds = onScreen(it)
            bounds.top >= page.viewport.top + page.viewport.height * 0.1f && bounds.bottom <= page.viewport.bottom - 200f
        }
    }

    /** The bounds of the text of [block] in the chapter, where the carets of the selection are. */
    fun bounds(block: Int): Rect = screen.quote.layout.paragraphs[block].bounds

    /** The bounds of the text of [block] in the window, where a finger touches it. */
    fun onScreen(block: Int): Rect = bounds(block).translate(0f, -page.shift)

    fun swipe(up: Boolean) {
        val viewport = main { page.viewport }
        val x = viewport.left + viewport.width * 0.85f
        val from = Offset(x, viewport.top + viewport.height * if (up) 0.8f else 0.25f)
        val to = Offset(x, viewport.top + viewport.height * if (up) 0.25f else 0.8f)
        val finger = Finger()

        finger.down(from)
        finger.glide(from, to, steps = 30)
        repeat(SETTLE_FRAMES) { frame() }
        finger.up(to)
        repeat(SETTLE_FRAMES * 3) { frame() }
    }

    fun <T> main(block: () -> T): T {
        var result: Result<T>? = null
        instrumentation.runOnMainSync { result = runCatching(block) }

        return checkNotNull(result).getOrThrow()
    }

    fun await(what: String, condition: () -> Boolean) {
        val deadline = SystemClock.uptimeMillis() + TIMEOUT_MS

        // The rule drives the frames of the page: animations, a scroll by accessibility among them, advance with it.
        while (!runCatching(condition).getOrDefault(false)) {
            check(SystemClock.uptimeMillis() < deadline) { "Timed out waiting for $what" }
            frame()
        }
    }

    /** Lets one frame of the page pass, its time and its work. */
    fun frame() {
        compose.mainClock.advanceTimeByFrame()
        SystemClock.sleep(FRAME_MS)
    }

    /** One finger on the touch screen, its events sent through the instrumentation in real time. */
    inner class Finger {
        private val downTime = SystemClock.uptimeMillis()

        fun down(at: Offset) = send(MotionEvent.ACTION_DOWN, at)

        fun up(at: Offset) = send(MotionEvent.ACTION_UP, at)

        fun glide(from: Offset, to: Offset, steps: Int) {
            for (step in 1..steps) {
                send(MotionEvent.ACTION_MOVE, from + (to - from) * (step / steps.toFloat()))
                frame()
            }
        }

        /** Holds the finger at [at] until the page scrolled [distance] pixels under it; returns how far it went. */
        fun holdWhileScrolling(at: Offset, distance: Float): Float {
            var scrolled = 0f
            var previous = main { page.shift }
            val deadline = SystemClock.uptimeMillis() + 40_000L
            var jitter = 0.5f

            while (scrolled < distance && SystemClock.uptimeMillis() < deadline) {
                send(MotionEvent.ACTION_MOVE, at + Offset(0f, jitter))
                jitter = -jitter
                // The page scrolls by the time its frames take: a few of them pass for each event, as on a phone.
                compose.mainClock.advanceTimeBy(HOLD_FRAMES * FRAME_MS)

                val current = main { page.shift }
                scrolled += current - previous
                previous = current
            }

            return scrolled
        }

        private fun send(action: Int, at: Offset) {
            val event = MotionEvent.obtain(downTime, SystemClock.uptimeMillis(), action, at.x, at.y, 0)
            event.source = InputDevice.SOURCE_TOUCHSCREEN
            instrumentation.sendPointerSync(event)
            event.recycle()
        }
    }
}

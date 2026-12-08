package com.novelrealm.mobile.feature.reader.chapter

import android.os.Build
import android.view.View
import android.view.Window
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.novelrealm.mobile.core.data.preferences.ReaderTheme
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.theme.materialDark
import com.novelrealm.mobile.core.ui.opening.Opening
import com.novelrealm.mobile.core.ui.opening.OpeningTrace
import com.novelrealm.mobile.feature.reader.page.ReaderPagePosition
import com.novelrealm.mobile.feature.reader.page.ReaderScreenState
import com.novelrealm.mobile.feature.reader.page.UNMEASURED_PERCENT
import com.novelrealm.mobile.feature.reader.page.rememberReaderPageVisit
import com.novelrealm.mobile.feature.reader.page.scrollForPercent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

private const val POSITION_DEBOUNCE_MILLIS = 600L
private const val LAYOUT_TIMEOUT_MILLIS = 3000L

@Composable
fun ReaderEffect(
    uiState: ReaderUiState,
    screen: ReaderScreenState,
    onScrollPercent: (ReaderAction.ScrollPercent) -> Unit,
    dark: Boolean = materialDark(),
) {
    val prefs = uiState.preferences
    val lightPaper = prefs.theme == ReaderTheme.LIGHT || prefs.theme == ReaderTheme.SEPIA
    val chromeVisible = screen.chrome.pageCovered || screen.chrome.barsVisible && !screen.quote.presented
    KeepScreenOnEffect(prefs.keepScreenOn)
    SystemBarsEffect(
        lightBackground = if (chromeVisible) !dark else lightPaper,
        hide = prefs.fullscreen && !screen.chrome.pageCovered && (!screen.chrome.barsVisible || screen.quote.presented),
    )

    ReadingPositionEffect(uiState, screen, onScrollPercent)
}

@Composable
internal fun Modifier.readingScroll(screen: ReaderScreenState): Modifier = nestedScroll(
    remember(screen) {
        object : NestedScrollConnection {
            private var previousOffset = 0

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                previousOffset = screen.scroll.value

                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (consumed.y != 0f) screen.recordReadingScroll(previousOffset)

                return Offset.Zero
            }
        }
    },
)

@Composable
private fun KeepScreenOnEffect(keepScreenOn: Boolean) {
    val view = LocalView.current
    LifecycleResumeEffect(view, keepScreenOn) {
        val original = view.keepScreenOn
        view.keepScreenOn = keepScreenOn
        onPauseOrDispose { view.keepScreenOn = original }
    }
}

@Composable
private fun SystemBarsEffect(lightBackground: Boolean, hide: Boolean) {
    val view = LocalView.current
    val window = LocalActivity.current?.window ?: return
    // The bars of the screen under the reader are read once: read again after a change of the reader's own, they
    // would be the reader's, the system applying a change of visibility a frame or more later.
    val previous = remember(window, view) { ReaderWindowBars(window, view, WindowInsetsControllerCompat(window, view)) }

    LifecycleResumeEffect(previous, lightBackground, hide) {
        previous.showReader(lightBackground, hide)
        onPauseOrDispose { previous.restore() }
    }
}

private class ReaderWindowBars(
    private val window: Window, view: View, private val controller: WindowInsetsControllerCompat,
) {
    private val status = controller.isAppearanceLightStatusBars
    private val navigation = controller.isAppearanceLightNavigationBars
    private val behavior = controller.systemBarsBehavior
    private val insets = ViewCompat.getRootWindowInsets(view)
    private val contrast = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && window.isNavigationBarContrastEnforced

    fun showReader(lightBackground: Boolean, hide: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) window.isNavigationBarContrastEnforced = false
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.isAppearanceLightStatusBars = lightBackground
        controller.isAppearanceLightNavigationBars = lightBackground

        val bars = WindowInsetsCompat.Type.systemBars()

        if (hide) controller.hide(bars) else controller.show(bars)
    }

    fun restore() {
        controller.isAppearanceLightStatusBars = status
        controller.isAppearanceLightNavigationBars = navigation
        controller.systemBarsBehavior = behavior

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) window.isNavigationBarContrastEnforced = contrast

        for (type in listOf(WindowInsetsCompat.Type.statusBars(), WindowInsetsCompat.Type.navigationBars())) {
            if (insets?.isVisible(type) == false) controller.hide(type) else controller.show(type)
        }
    }
}

@Composable
private fun ReadingPositionEffect(
    uiState: ReaderUiState,
    screen: ReaderScreenState,
    onScrollPercent: (ReaderAction.ScrollPercent) -> Unit,
) {
    val send by rememberUpdatedState(onScrollPercent)
    val visit = rememberReaderPageVisit(screen)
    val topInset = with(LocalDensity.current) { NrSize.bar.roundToPx() }
    val chapter = uiState.chapter
    val view = LocalView.current

    LaunchedEffect(screen, uiState.isLoading) {
        if (uiState.isLoading || chapter == null || chapter.content.isBlank()) return@LaunchedEffect

        screen.swipe.reset()

        if (!visit.initialized) {
            val position = visit.position
            val block = screen.focus.requestedBlock

            when {
                position != null -> screen.restore(position)
                uiState.route.openComments && chapter.id == uiState.route.chapterId -> screen.scrollToDiscussion()
                block >= 0 -> {
                    screen.focusOnBlock(block, topInset, this)
                }
                uiState.initialPercent > 0 -> {
                    val max = snapshotFlow { screen.textScrollMax.takeIf { screen.textBottom > 0 &&
                        screen.scroll.viewportSize > 0 } }
                        .filterNotNull().first()
                    screen.scroll.scrollTo(scrollForPercent(uiState.initialPercent, max))
                }
            }

            visit.initialized = true
            OpeningTrace.endAfterDraw(Opening.Reader, view)
        }

        screen.trackReadingPosition { send(it) }
    }

    LaunchedEffect(uiState.preferences, screen) {
        val position = screen.beforeReflow ?: return@LaunchedEffect
        withFrameNanos { }
        screen.restore(position)
        screen.beforeReflow = null
    }
}

private suspend fun ReaderScreenState.scrollToDiscussion() {
    val top = snapshotFlow { discussionTop.takeIf { it > 0 && scroll.viewportSize > 0 } }.filterNotNull().first()
    chrome.hideBars()
    scroll.scrollTo(top)
}

private suspend fun ReaderScreenState.restore(position: ReaderPagePosition) {
    val target = withTimeoutOrNull(LAYOUT_TIMEOUT_MILLIS) {
        snapshotFlow { position.offset(this@restore).takeIf { textBottom > 0 && scroll.viewportSize > 0 } }
            .filterNotNull().first()
    }

    if (target != null) scroll.scrollTo(target)
}

private suspend fun ReaderScreenState.trackReadingPosition(send: (ReaderAction.ScrollPercent) -> Unit) {
    var lastPartial: Int? = null

    try {
        snapshotFlow { lastReadingPercent }.collectLatest { value ->
            if (value == UNMEASURED_PERCENT) return@collectLatest

            lastPartial = value.takeIf { it < FINISHED_PERCENT }

            if (lastPartial != null) delay(POSITION_DEBOUNCE_MILLIS)
            send(ReaderAction.ScrollPercent(value, chapterId))
        }
    } finally {
        lastPartial?.let { send(ReaderAction.ScrollPercent(it, chapterId, leaving = true)) }
    }
}

private suspend fun ReaderScreenState.focusOnBlock(block: Int, topInset: Int, scope: CoroutineScope) {
    val offset = withTimeoutOrNull(LAYOUT_TIMEOUT_MILLIS) { focus.awaitOffset(block) } ?: return
    scroll.scrollTo((offset - topInset).coerceAtLeast(0))
    chrome.hideBars()
    focus.reached()
    scope.launch { focus.highlight(block) }
}

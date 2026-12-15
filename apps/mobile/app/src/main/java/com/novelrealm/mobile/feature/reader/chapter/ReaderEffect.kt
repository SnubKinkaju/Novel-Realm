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
import com.novelrealm.mobile.feature.reader.page.PageOpening
import com.novelrealm.mobile.feature.reader.page.ReaderScreenState
import com.novelrealm.mobile.feature.reader.page.UNMEASURED_PERCENT
import com.novelrealm.mobile.feature.reader.page.opening
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

private const val POSITION_DEBOUNCE_MILLIS = 600L
private const val LAYOUT_TIMEOUT_MILLIS = 3000L

@Composable
internal fun ReaderEffect(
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

/**
 * Completes the opening of the page once it shows: the discussion it opens on, which the page measures first; the
 * passage it opens on, highlighted, its thread opened if a comment was asked for. Then follows the reading position.
 * The place itself the page takes in its first frame (`ChapterPage`).
 */
@Composable
private fun ReadingPositionEffect(
    uiState: ReaderUiState,
    screen: ReaderScreenState,
    onScrollPercent: (ReaderAction.ScrollPercent) -> Unit,
) {
    val send by rememberUpdatedState(onScrollPercent)
    val chapter = uiState.chapter
    val view = LocalView.current
    val topInset = with(LocalDensity.current) { NrSize.bar.roundToPx() }

    LaunchedEffect(screen, uiState.isLoading) {
        if (uiState.isLoading || chapter == null || chapter.content.isBlank()) return@LaunchedEffect

        screen.swipe.reset()

        if (!screen.visit.initialized) {
            when (val opening = uiState.opening(screen)) {
                PageOpening.Discussion -> screen.scrollToDiscussion()
                is PageOpening.Passage -> {
                    screen.chrome.hideBars()
                    screen.focus.reached()
                    launch { screen.focus.highlight(opening.block) }
                }
                // A passage gone from the text has no place on the page: its thread opens over where the page opens.
                else -> screen.focus.reached()
            }

            screen.visit.initialized = true
            OpeningTrace.endAfterDraw(Opening.Reader, view)
        }

        launch { screen.followReadingPercent() }
        screen.trackReadingPosition { send(it) }
    }

    // A quote started where the page does not show, from the thread of a passage, brings its passage on screen.
    LaunchedEffect(screen) {
        snapshotFlow { screen.quote.range?.start?.block }.filterNotNull().collect { block ->
            if (block !in screen.page.shownBlocks) {
                screen.page.state.scrollToItem(screen.page.item(block), screen.page.gapAbove(block) - topInset)
            }
        }
    }

    // A change of the type that leaves the page as it was, a theme, keeps no line to restore.
    LaunchedEffect(uiState.preferences, screen) {
        withFrameNanos { }
        screen.beforeReflow = null
    }
}

private suspend fun ReaderScreenState.scrollToDiscussion() {
    val top = withTimeoutOrNull(LAYOUT_TIMEOUT_MILLIS) {
        snapshotFlow { discussionTop.takeIf { it > 0 } }.filterNotNull().first()
    } ?: return

    chrome.hideBars()
    page.state.scrollToItem(page.endItem, top)
}

private suspend fun ReaderScreenState.followReadingPercent() {
    var previous = UNMEASURED_PERCENT

    snapshotFlow { percent }.collect { current ->
        recordReadingPercent(previous, current)
        previous = current
    }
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

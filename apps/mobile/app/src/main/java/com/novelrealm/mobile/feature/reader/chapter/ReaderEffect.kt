package com.novelrealm.mobile.feature.reader.chapter

import android.app.Activity
import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.novelrealm.mobile.feature.reader.page.percentFraction
import com.novelrealm.mobile.feature.reader.page.ReaderScreenState
import com.novelrealm.mobile.feature.reader.page.UNMEASURED_PERCENT
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

private const val POSITION_DEBOUNCE_MILLIS = 600L
private const val RESTORE_TIMEOUT_MILLIS = 1500L
private const val LAYOUT_TIMEOUT_MILLIS = 3000L

/** A passage reached by "go to passage" stops this far below the top: glued to the edge it reads badly. */
private const val PASSAGE_TOP_MARGIN_PX = 160

/** The positions worth restoring: neither the top of the chapter nor its end. */
private val ResumablePercents = 1..99

/** What the reader does to the window and to its page on its own: the screen, the system bars and the scroll. */
@Composable
fun ReaderEffect(
    uiState: ReaderUiState,
    screen: ReaderScreenState,
    onScrollPercent: (Int) -> Unit,
) {
    KeepScreenOnEffect(keepScreenOn = uiState.preferences.keepScreenOn)
    SystemBarsEffect(
        fullscreen = uiState.preferences.fullscreen,
        showBars = screen.chrome.barsVisible || screen.chrome.pageCovered,
    )

    ReadingPositionEffect(uiState = uiState, screen = screen, onScrollPercent = onScrollPercent)
    OpenCommentsEffect(uiState = uiState, screen = screen)
    HighlightPassageEffect(uiState = uiState, screen = screen)
}

suspend fun ScrollState.scrollToFraction(fraction: Float) {
    val max = maxValue

    if (max in 1 until Int.MAX_VALUE) scrollTo((fraction * max).toInt())
}

/** Prevents sleep while reading, and gives the normal behaviour back on leaving, so that it does not leak. */
@Composable
private fun KeepScreenOnEffect(keepScreenOn: Boolean) {
    val view = LocalView.current
    DisposableEffect(keepScreenOn) {
        view.keepScreenOn = keepScreenOn
        onDispose { view.keepScreenOn = false }
    }
}

/** Fullscreen hides the system bars, which come back with the reader's own bars, a panel, or on leaving. */
@Composable
private fun SystemBarsEffect(fullscreen: Boolean, showBars: Boolean) {
    val view = LocalView.current
    DisposableEffect(fullscreen, showBars) {
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowInsetsControllerCompat(it, view) }
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE

        if (fullscreen && !showBars) {
            controller?.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }

        onDispose { controller?.show(WindowInsetsCompat.Type.systemBars()) }
    }
}

@Composable
private fun ReadingPositionEffect(
    uiState: ReaderUiState,
    screen: ReaderScreenState,
    onScrollPercent: (Int) -> Unit,
) {
    val currentOnScrollPercent by rememberUpdatedState(onScrollPercent)

    LaunchedEffect(uiState.chapter?.id, uiState.isLoading) {
        if (uiState.isLoading || uiState.chapter == null) return@LaunchedEffect

        screen.swipe.reset()
        screen.scroll.scrollTo(0)

        // Coming from a quote, the resume position must not take the place of the passage the reader came for.
        val target = if (uiState.route.block >= 0) 0 else uiState.initialPercent
        screen.scroll.restorePercent(target)

        snapshotFlow { screen.percent }.collectLatest { percent ->
            if (percent != UNMEASURED_PERCENT) {
                delay(POSITION_DEBOUNCE_MILLIS)
                currentOnScrollPercent(percent)
            }
        }
    }
}

/**
 * The deep link of a chapter comment notification: the discussion lives at the bottom of the page. It applies to the
 * chapter the notification named only, not after a swipe to another one.
 */
@Composable
private fun OpenCommentsEffect(uiState: ReaderUiState, screen: ReaderScreenState) {

    LaunchedEffect(uiState.chapter?.id, uiState.isLoading) {
        val namedChapterShown = !uiState.isLoading && uiState.chapter?.id == uiState.route.chapterId

        if (!uiState.route.openComments || !namedChapterShown) return@LaunchedEffect

        val max = screen.scroll.awaitMeasuredMax(LAYOUT_TIMEOUT_MILLIS) ?: return@LaunchedEffect
        screen.scroll.animateScrollTo(max)
        screen.chrome.hideBars()
    }
}

/**
 * Reaches the requested passage once it is measured. The page is not a lazy list: every block is laid out, so its
 * position is known after the first layout.
 */
@Composable
private fun HighlightPassageEffect(uiState: ReaderUiState, screen: ReaderScreenState) {
    val block = uiState.route.block

    LaunchedEffect(uiState.chapter?.id, block, uiState.isLoading) {
        if (block < 0 || uiState.isLoading || uiState.chapter == null) return@LaunchedEffect

        val y = withTimeoutOrNull(LAYOUT_TIMEOUT_MILLIS) { screen.focus.awaitOffset(block) } ?: return@LaunchedEffect
        screen.scroll.animateScrollTo((y - PASSAGE_TOP_MARGIN_PX).coerceAtLeast(0))
        screen.chrome.hideBars()
        screen.focus.highlight(block)
    }
}

private suspend fun ScrollState.restorePercent(percent: Int) {
    if (percent !in ResumablePercents) return

    val max = awaitMeasuredMax(RESTORE_TIMEOUT_MILLIS) ?: return
    scrollTo((percentFraction(percent) * max).toInt())
}

private suspend fun ScrollState.awaitMeasuredMax(timeoutMillis: Long): Int? = withTimeoutOrNull(timeoutMillis) {
    snapshotFlow { maxValue }.first { it != Int.MAX_VALUE && it > 0 }
}

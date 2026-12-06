// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.feature.novel.page

import com.novelrealm.mobile.core.designsystem.scaffold.ScaffoldBars
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.novelrealm.client.model.ResumeMode
import com.novelrealm.mobile.core.designsystem.refresh.PullRefresh
import com.novelrealm.mobile.core.designsystem.refresh.PullRefreshSpec
import com.novelrealm.mobile.core.designsystem.frame.NrFrame
import com.novelrealm.mobile.core.designsystem.frame.NrScreen
import com.novelrealm.mobile.core.designsystem.frame.NrTopBarSpec
import com.novelrealm.mobile.core.designsystem.motion.rememberReducedMotion
import com.novelrealm.mobile.core.designsystem.notice.NrSnackbarHost
import com.novelrealm.mobile.core.designsystem.placeholder.LoadingScreen
import com.novelrealm.mobile.core.designsystem.scaffold.Scaffold
import com.novelrealm.mobile.feature.novel.bars.NovelTopBar
import com.novelrealm.mobile.feature.novel.detail.NovelDetailAction
import com.novelrealm.mobile.feature.novel.download.summaryOf
import com.novelrealm.mobile.feature.novel.filter.ChapterSettingsSheet
import com.novelrealm.mobile.feature.novel.library.CategoryPickerDialog
import com.novelrealm.mobile.feature.novel.library.NovelLibraryAction
import com.novelrealm.mobile.feature.novel.resume.ResumeActions
import com.novelrealm.mobile.feature.novel.resume.ResumeBar
import com.novelrealm.mobile.feature.novel.selection.ChapterSelectionBar

private const val CHAPTER_PANE_SHARE = 0.5f

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NovelPage(data: NovelPageData, onAction: (NovelDetailAction) -> Unit,
    modifier: Modifier = Modifier) {
    val page = data.page
    val state = rememberNovelPageState(page.novelId)
    val back = state.backAction(page)
    val latest by rememberUpdatedState(data)
    // Every row takes this callback: one that captured the page would be new at each emission and recompose them all.
    val act = remember(state, onAction) { { action: NovelDetailAction -> state.dispatch(action, latest, onAction) } }
    BackHandler(enabled = back != NovelDetailAction.Back) { onAction(back) }
    LaunchedEffect(page.awaitingChapters, page.filter.isActive, page.searchOpen, page.filtersOpen) {
        state.restoreList(data)
    }

    val feedback = novelFeedback(data, act)

    if (data.opening) {
        LoadingScreen(modifier)
    } else if (page.novel == null) {
        NrScreen(NrFrame.Detail(NrTopBarSpec("Roman", data.navigation.onBack)), feedback, modifier) {}
    } else {
        Scaffold(modifier, bars = ScaffoldBars(topBar = { NovelTopBar(page, data.library, state.list, act) },
            bottomBar = {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                    ReadingBar(data, state, act)
                    ChapterSelectionBar(data.downloads.summaryOf(page), act)
                }
            },
            snackbarHost = { feedback.notices?.let { NrSnackbarHost(it) } })) { padding ->

            val barInset = with(LocalDensity.current) { padding.calculateTopPadding().roundToPx() }
            SideEffect { state.barInset = barInset }

            PullRefresh(PullRefreshSpec(page.isRefreshing, !page.selection.isActive, { act(NovelDetailAction.Refresh) },
                PaddingValues(top = padding.calculateTopPadding()))) {
                NovelPageBody(data, state.list, padding, act)

                PageError(data, act, Modifier.fillMaxWidth().padding(top = padding.calculateTopPadding()))
            }
        }
    }

    if (page.filtersOpen) ChapterSettingsSheet(page, act)

    if (data.library.picker) CategoryPickerDialog(data.library, { act(NovelDetailAction.Library(it)) },
        { act(NovelDetailAction.Library(NovelLibraryAction.Dismiss)) })
}

@Composable
private fun PageError(data: NovelPageData, act: (NovelDetailAction) -> Unit, modifier: Modifier = Modifier) {
    val libraryError = data.library.error?.takeUnless { data.library.picker }
    val message = data.page.listError ?: libraryError ?: return
    val action = if (data.page.listError != null) NovelDetailAction.DismissListError
        else NovelDetailAction.Library(NovelLibraryAction.ClearError)

    Surface(modifier, color = MaterialTheme.colorScheme.errorContainer) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(message, Modifier.weight(1f).padding(12.dp))
            TextButton({ act(action) }) { Text("Fermer") }
        }
    }
}

/** The selection bar takes its place, and search hides it, like Mihon's resume button, which leaves the list still. */
@Composable
private fun ReadingBar(data: NovelPageData, state: NovelPageState, act: (NovelDetailAction) -> Unit) {
    val page = data.page
    val target = page.resumeTarget
    val shown = target != null && !page.selection.isActive && !page.searchOpen &&
        page.resume?.mode != ResumeMode.REREAD
    val placement = if (usesTwoNovelPanes()) {
        Modifier.fillMaxWidth().wrapContentWidth(Alignment.End).fillMaxWidth(CHAPTER_PANE_SHARE)
    } else Modifier

    val scope = rememberCoroutineScope()
    val glide = !rememberReducedMotion()

    AnimatedVisibility(shown, placement, enter = expandVertically(expandFrom = Alignment.Bottom),
        exit = shrinkVertically(shrinkTowards = Alignment.Bottom)) {
        val resume = target ?: return@AnimatedVisibility
        ResumeBar(resume, ResumeActions({ act(NovelDetailAction.OpenChapter(resume.chapter.id, resume.fromTop)) },
            state.locator(resume.chapter, data.chapters, scope, glide)))
    }
}

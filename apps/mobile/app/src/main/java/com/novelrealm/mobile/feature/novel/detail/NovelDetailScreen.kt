package com.novelrealm.mobile.feature.novel.detail

import androidx.compose.runtime.SideEffect
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.R
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.client.model.MessageShareResponse
import com.novelrealm.client.model.NovelDetailResponse
import com.novelrealm.mobile.core.ui.lifecycle.ReloadEffect
import com.novelrealm.mobile.core.ui.opening.Opening
import com.novelrealm.mobile.core.ui.opening.ReportOpened
import com.novelrealm.mobile.feature.novel.download.ChapterDownloadRequest
import com.novelrealm.mobile.feature.novel.download.NovelDownloadAction
import com.novelrealm.mobile.feature.novel.download.NovelDownloadPanel
import com.novelrealm.mobile.feature.novel.download.NovelDownloadUiState
import com.novelrealm.mobile.feature.novel.download.endsSelection
import com.novelrealm.mobile.feature.novel.download.resolve
import com.novelrealm.mobile.feature.novel.library.NovelLibraryViewModel
import com.novelrealm.mobile.feature.novel.page.NovelPage
import com.novelrealm.mobile.feature.novel.page.NovelPageData
import com.novelrealm.mobile.feature.novel.selection.ChapterSelectionChange

/** The card a message carries for this novel. */
private fun NovelDetailResponse.messageShare() = MessageShareResponse(blockIndex = null, chapterId = null,
    chapterNumber = null, coverUrl = coverImageUrl, novelId = id, novelTitle = title, quoteId = null,
    quoteText = null, spoiler = false, spoilerHidden = false)

/** Follows the actions that leave the page for another screen, and hands the others to the page, [onAction]. */
private fun NovelDetailUiState.follow(action: NovelDetailAction, navigation: NovelDetailNavigation,
    onAction: (NovelDetailAction) -> Unit) {
    when (action) {
        NovelDetailAction.Back -> navigation.onBack()
        NovelDetailAction.OpenReviews -> navigation.onOpenReviews(novelId, hasReadAllChapters)
        NovelDetailAction.OpenWebView -> site?.webUrl?.let { navigation.onOpenWebView(it, novel?.title.orEmpty()) }
        is NovelDetailAction.SearchGenre -> genreSearch(action, navigation)
        NovelDetailAction.SendTo -> novel?.let { navigation.onSendTo(it.messageShare()) }
        NovelDetailAction.Migrate -> navigation.onMigrate(novelId)
        else -> onAction(action)
    }
}

/** Starts the download the request names, and ends the selection it was made from when it asks to. */
private fun ChapterDownloadRequest.start(page: NovelDetailUiState, downloads: NovelDownloadUiState,
    onDownload: (NovelDownloadAction) -> Unit, select: (ChapterSelectionChange) -> Unit) {
    resolve(page, downloads)?.let(onDownload)

    if (endsSelection) select(ChapterSelectionChange.Clear)
}

/** As Mihon's genre search: in the source of the novel when the member added it, otherwise on the server. */
private fun NovelDetailUiState.genreSearch(action: NovelDetailAction.SearchGenre, navigation: NovelDetailNavigation) {
    val sourceId = site?.sourceId

    when (sourceId) {
        null -> navigation.onSearch(action.name, action.id)
        else -> navigation.onSourceGenre(sourceId, action.name)
    }
}

/**
 * Does once what the page of the novel's site asked, [request], as soon as the chapters arrive: a page put back on the
 * screen does not do it again.
 */
@Composable
private fun AskedOnOpening(request: NovelPageRequest?, ready: Boolean, apply: (NovelPageRequest) -> Unit) {
    var done by rememberSaveable { mutableStateOf(false) }
    val latest by rememberUpdatedState(apply)

    SideEffect(ready) {
        if (request != null && ready && !done) {
            done = true
            latest(request)
        }
    }
}

@Composable
fun NovelDetailScreen(navigation: NovelDetailNavigation, modifier: Modifier = Modifier,
    viewModel: NovelDetailViewModel = viewModel(factory = NovelDetailViewModel.Factory),
    libraryViewModel: NovelLibraryViewModel = viewModel(factory = NovelLibraryViewModel.Factory)) {
    val page by viewModel.uiState.collectAsStateWithLifecycle()
    val library by libraryViewModel.uiState.collectAsStateWithLifecycle()
    val onAction = viewModel::onAction
    val select: (ChapterSelectionChange) -> Unit = { onAction(NovelDetailAction.ChangeSelection(it)) }

    val chapterPattern = stringResource(R.string.common_chapter_number)
    SideEffect(onAction, chapterPattern) {
        onAction(NovelDetailAction.ChapterTitlePattern(chapterPattern))
    }

    ReloadEffect(returnsOnly = true) { onAction(NovelDetailAction.RefreshProgress) }
    ReportOpened(Opening.Novel, ready = page.novel != null)

    NovelDownloadPanel { downloads, onDownload ->
        AskedOnOpening(navigation.opening, ready = page.novel != null && page.chapters.isNotEmpty()) { asked ->
            if (asked.filters) onAction(NovelDetailAction.ShowFilters(true))

            asked.download?.let { amount ->
                ChapterDownloadRequest.Amount(amount, asked.count).start(page, downloads, onDownload, select)
            }
        }

        NovelPage(NovelPageData(page, library, navigation, downloads), { action ->
            when (action) {
                is NovelDetailAction.OpenChapter -> if (page.selection.isActive) {
                    select(ChapterSelectionChange.Toggle(action.chapterId))
                } else {
                    navigation.onOpenReader(page.novelId, action.chapterId, action.fromTop)
                }
                is NovelDetailAction.Library -> libraryViewModel.onAction(action.action)
                is NovelDetailAction.Download -> action.request.start(page, downloads, onDownload, select)
                else -> page.follow(action, navigation, onAction)
            }
        }, modifier)
    }
}

package com.novelrealm.mobile.feature.novel.detail

import androidx.compose.runtime.SideEffect
import androidx.compose.ui.res.stringResource
import com.novelrealm.mobile.R
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.client.model.MessageShareResponse
import com.novelrealm.client.model.NovelDetailResponse
import com.novelrealm.mobile.core.ui.lifecycle.ReloadEffect
import com.novelrealm.mobile.core.ui.opening.Opening
import com.novelrealm.mobile.core.ui.opening.ReportOpened
import com.novelrealm.mobile.feature.novel.download.NovelDownloadPanel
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
        NovelPage(NovelPageData(page, library, navigation, downloads), { action ->
            when (action) {
                is NovelDetailAction.OpenChapter -> if (page.selection.isActive) {
                    select(ChapterSelectionChange.Toggle(action.chapterId))
                } else {
                    navigation.onOpenReader(page.novelId, action.chapterId, action.fromTop)
                }
                NovelDetailAction.Back -> navigation.onBack()
                NovelDetailAction.OpenReviews -> navigation.onOpenReviews(page.novelId, page.hasReadAllChapters)
                NovelDetailAction.SendTo -> page.novel?.let { navigation.onSendTo(it.messageShare()) }
                is NovelDetailAction.Library -> libraryViewModel.onAction(action.action)
                is NovelDetailAction.Download -> {
                    action.request.resolve(page, downloads)?.let(onDownload)

                    if (action.request.endsSelection) select(ChapterSelectionChange.Clear)
                }
                else -> onAction(action)
            }
        }, modifier)
    }
}

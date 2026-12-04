package com.novelrealm.mobile.ui.reader.chapter.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.di.ServiceLocator
import com.novelrealm.mobile.ui.gif.GifPickerViewModel
import com.novelrealm.mobile.ui.reader.appearance.ReaderPreferencesViewModel
import com.novelrealm.mobile.ui.reader.chapter.overlay.ChapterSocialState
import com.novelrealm.mobile.ui.reader.chapter.session.ReaderRepositories
import com.novelrealm.mobile.ui.reader.chapter.session.ReaderViewModel
import com.novelrealm.mobile.ui.reader.comment.discussion.ChapterCommentsViewModel
import com.novelrealm.mobile.ui.reader.passage.social.PassageSocialViewModel
import com.novelrealm.mobile.ui.reader.quote.ChapterQuoteViewModel

data class ReaderViewModels(
    val reader: ReaderViewModel,
    val preferences: ReaderPreferencesViewModel,
    val gifPicker: GifPickerViewModel,
)

/** Keyed by the chapter id, so that changing chapter brings a fresh discussion with nothing to empty by hand. */
data class ChapterViewModels(
    val comments: ChapterCommentsViewModel,
    val quote: ChapterQuoteViewModel,
    val passages: PassageSocialViewModel,
)

@Composable
fun readerViewModels(route: ReaderRoute): ReaderViewModels = ReaderViewModels(
    reader = viewModel {
        val repositories = ReaderRepositories(
            chapters = ServiceLocator.chapterRepository,
            progress = ServiceLocator.progressRepository,
            favorites = ServiceLocator.favoriteRepository,
            writeScope = ServiceLocator.appScope,
        )
        ReaderViewModel(repositories, route.novelId, route.chapterId)
    },
    preferences = viewModel { ReaderPreferencesViewModel(ServiceLocator.preferencesStore) },
    gifPicker = viewModel { GifPickerViewModel(ServiceLocator.gifRepository, ServiceLocator.gifFavoritesStore) },
)

@Composable
fun chapterViewModels(chapterId: Long): ChapterViewModels = ChapterViewModels(
    comments = viewModel(key = "comments-$chapterId") {
        ChapterCommentsViewModel(
            chapterId = chapterId,
            commentRepository = ServiceLocator.commentRepository,
            userRepository = ServiceLocator.userRepository,
            gifRepository = ServiceLocator.gifRepository,
        )
    },
    quote = viewModel(key = "quotes-$chapterId") { ChapterQuoteViewModel(chapterId, ServiceLocator.quoteRepository) },
    passages = viewModel(key = "passages-$chapterId") {
        PassageSocialViewModel(
            chapterId = chapterId,
            passageRepository = ServiceLocator.passageRepository,
            userRepository = ServiceLocator.userRepository,
            gifRepository = ServiceLocator.gifRepository,
        )
    },
)

@Composable
fun ChapterViewModels.collectSocialState(): ChapterSocialState {
    val commentsState by comments.state.collectAsState()
    val quoteState by quote.state.collectAsState()
    val passagesState by passages.state.collectAsState()

    return ChapterSocialState(comments = commentsState, quote = quoteState, passages = passagesState)
}

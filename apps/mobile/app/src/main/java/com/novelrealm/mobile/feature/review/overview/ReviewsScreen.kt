package com.novelrealm.mobile.feature.review.overview

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.RateReview
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.core.designsystem.appbar.AppBar
import com.novelrealm.mobile.core.designsystem.appbar.AppBarOptions
import com.novelrealm.mobile.core.designsystem.button.ScrollFloatingActionButton
import com.novelrealm.mobile.core.designsystem.connectivity.networkAvailable
import com.novelrealm.mobile.core.designsystem.frame.NrFrame
import com.novelrealm.mobile.core.designsystem.frame.NrMessage
import com.novelrealm.mobile.core.designsystem.frame.NrMessageActionSpec
import com.novelrealm.mobile.core.designsystem.frame.NrPhase
import com.novelrealm.mobile.core.designsystem.frame.NrScreen
import com.novelrealm.mobile.core.designsystem.frame.NrScreenFeedback
import com.novelrealm.mobile.core.designsystem.text.resolve
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.placeholder.LoadingScreen
import com.novelrealm.mobile.core.designsystem.placeholder.NrSkeletonPattern
import com.novelrealm.mobile.core.designsystem.scaffold.Scaffold
import com.novelrealm.mobile.core.designsystem.scaffold.ScaffoldBars
import com.novelrealm.mobile.core.ui.lifecycle.ReloadEffect
import com.novelrealm.mobile.feature.review.list.ReviewList

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewsScreen(navigation: ReviewsNavigation, modifier: Modifier = Modifier,
    viewModel: ReviewsViewModel = reviewsViewModel(navigation)) {
    val page by viewModel.uiState.collectAsStateWithLifecycle()
    ReloadEffect(returnsOnly = true) { viewModel.onAction(ReviewsAction.Returned) }

    val editorRoute = navigation.route?.edit ?: page.editorRoute
    var editing by rememberSaveable { mutableStateOf(editorRoute) }
    val close = {
        if (editing && !editorRoute) editing = false else navigation.onBack()
    }

    val back = reviewEditorBack(page, editing, close, viewModel::onAction)

    val list = rememberLazyListState()
    Column(modifier) {
        Scaffold(Modifier.weight(1f), bars = ScaffoldBars(topBar = { AppBar(page.title(editing), options =
            AppBarOptions(navigateUp = back)) }, floatingActionButton = {
            if (!editing && page.hasLoaded) {
                ScrollFloatingActionButton(stringResource(page.editButtonLabel), Icons.Outlined.RateReview,
                    { editing = true }, list)
            }
        })) { padding ->
            Column(Modifier.fillMaxSize().padding(padding)) {
                page.ReviewBody(editing, navigation, list, viewModel::onAction)
            }
        }

        page.publicationSource()?.let { navigation.publication(it) }
    }
}

@Composable
private fun ReviewsUiState.ReviewBody(editing: Boolean, navigation: ReviewsNavigation,
    list: LazyListState, onAction: (ReviewsAction) -> Unit) {
    val feedback = editorFeedback(this, onAction)

    when {
        isLoading -> LoadingScreen()
        !hasLoaded && error != null -> NrScreen(NrFrame.Detail(), feedback) {}
        editing -> MyReviewCard(this, onAction, Modifier.verticalScroll(rememberScrollState()))
        else -> ReviewList(this, list, showReviewText || navigation.route?.caughtUp == true, onAction)
    }
}

@Composable
private fun reviewsViewModel(navigation: ReviewsNavigation): ReviewsViewModel {
    val novelId = navigation.route?.novelId

    return viewModel(
        navigation.owner ?: checkNotNull(LocalViewModelStoreOwner.current),
        key = novelId?.let { "reviews-$it" },
        factory = ReviewsViewModel.factory(novelId),
    )
}

@Composable
@ReadOnlyComposable
private fun ReviewsUiState.title(editing: Boolean): String = when {
    !editing -> stringResource(R.string.review_overview_title)
    myReview == null -> stringResource(R.string.review_overview_write_label)
    else -> stringResource(R.string.review_overview_edit_label)
}

@Composable
private fun reviewEditorBack(page: ReviewsUiState, editing: Boolean, close: () -> Unit,
    onAction: (ReviewsAction) -> Unit): () -> Unit {
    val back = {
        if (!page.isSaving) {
            onAction(ReviewsAction.DiscardDraft)
            close()
        }
    }

    BackHandler(enabled = editing, onBack = back)

    val finish by rememberUpdatedState {
        onAction(ReviewsAction.AcknowledgeSave)
        close()
    }

    SideEffect(page.saved) { if (page.saved) finish() }

    return back
}

@Composable
private fun editorFeedback(page: ReviewsUiState, onAction: (ReviewsAction) -> Unit): NrScreenFeedback {
    val retry = { onAction(ReviewsAction.Retry) }
    val message = NrMessage(stringResource(R.string.review_overview_unavailable_title), page.error?.resolve().orEmpty(),
        NrMessageActionSpec(stringResource(R.string.common_retry), retry))
    val offline = page.connectionFailed &&
        !networkAvailable()
    val phase = when {
        page.isLoading -> NrPhase.Loading(NrSkeletonPattern.Text)
        offline -> NrPhase.Offline(message.copy(title = stringResource(R.string.review_overview_offline_title)),
            hasContent = page.hasLoaded)
        page.error != null && !page.hasLoaded -> NrPhase.Error(message)
        else -> NrPhase.Content
    }

    return NrScreenFeedback(phase, banner = message.takeIf { page.hasLoaded && page.error != null && !offline })
}

private fun ReviewsUiState.publicationSource(): Long? = myReview?.id?.takeUnless { dirty || isSaving }

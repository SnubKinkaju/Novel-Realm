package com.novelrealm.mobile.feature.profile.similar

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.core.data.readersearch.SuggestedReaders
import com.novelrealm.mobile.core.ui.person.PersonCarousel
import com.novelrealm.mobile.core.ui.person.SuggestionEvents
import com.novelrealm.mobile.core.ui.person.SuggestionsView
import com.novelrealm.mobile.feature.profile.overview.ProfileAction
import com.novelrealm.mobile.feature.profile.overview.ProfileNavigation
import com.novelrealm.mobile.feature.profile.visit.PublicProfileRoute

/**
 * “Suggestions for you” under a profile just followed: readers close to it, as cards. Nothing shows while they
 * load, with fewer than four, or once each was followed or dismissed.
 */
@Composable
internal fun ProfileSimilarPanel(args: ProfileSimilarArgs, modifier: Modifier = Modifier,
    viewModel: ProfileSimilarViewModel = viewModel(key = "profile-similar-${args.memberId}",
        factory = ProfileSimilarViewModel.factory(args.memberId))) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val send = viewModel::onAction
    val events = SuggestionEvents({ args.navigation.onOpen(PublicProfileRoute(it.id)) },
        { send(ProfileSimilarAction.Follow(it)) }, { send(ProfileSimilarAction.Dismiss(it)) },
        args.navigation.onFindReaders)

    val error = state.notices.firstOrNull()

    if (error != null) {
        SideEffect(error.id) {
            args.onAction(ProfileAction.SuggestionError(error))
            send(ProfileSimilarAction.NoticeHandled(error.id))
        }
    }

    if (!state.shown()) return
    PersonCarousel(SuggestionsView(state.rows, state.busy), events, modifier,
        close = { args.onAction(ProfileAction.CloseSimilar) })
}

private const val SHOWN_FROM = 4

private fun SuggestedReaders.shown(): Boolean = loaded && !failed &&
    (rows.size >= SHOWN_FROM || touched.isNotEmpty()) && rows.any { it.member.id !in touched }

/** Where the carousel of a profile leads, and how it folds away. */
internal data class ProfileSimilarArgs(val memberId: Long, val navigation: ProfileNavigation,
    val onAction: (ProfileAction) -> Unit)

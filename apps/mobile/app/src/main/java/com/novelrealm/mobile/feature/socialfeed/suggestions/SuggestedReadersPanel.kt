package com.novelrealm.mobile.feature.socialfeed.suggestions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PersonSearch
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.core.data.readersearch.SuggestedReaders
import com.novelrealm.mobile.core.designsystem.button.NrButton
import com.novelrealm.mobile.core.designsystem.button.NrButtonKind
import com.novelrealm.mobile.core.designsystem.button.NrButtonSpec
import com.novelrealm.mobile.core.designsystem.icon.NrIcon
import com.novelrealm.mobile.core.designsystem.icon.NrIconSpec
import com.novelrealm.mobile.core.designsystem.notice.NrSnackbarHost
import com.novelrealm.mobile.core.designsystem.spacing.NrLayout
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextOptions
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.core.ui.noticequeue.memberErrors
import com.novelrealm.mobile.core.ui.person.PersonCarousel
import com.novelrealm.mobile.core.ui.person.SuggestionEvents
import com.novelrealm.mobile.core.ui.person.SuggestionsSection
import com.novelrealm.mobile.core.ui.person.SuggestionsView

private const val SECTION = 5
private const val CAROUSEL = 8
private const val CAROUSEL_MIN = 4

/** Where a suggestion leads: a reader's profile, or « Rechercher des lecteurs » for « Voir tout ». */
internal data class SuggestionLinks(val profile: (Long) -> Unit, val seeAll: () -> Unit)

private fun events(links: SuggestionLinks, send: (SuggestedReadersAction) -> Unit) = SuggestionEvents(
    { links.profile(it.id) }, { send(SuggestedReadersAction.Follow(it)) },
    { send(SuggestedReadersAction.Dismiss(it)) }, links.seeAll)

/**
 * « Abonnements » with nothing to show: one sentence true whether the member follows no one or follows readers who
 * have not posted, a way to « Communauté », then five readers to follow right here.
 */
@Composable
internal fun FollowingFeedPanel(links: SuggestionLinks, community: () -> Unit, modifier: Modifier = Modifier,
    viewModel: SuggestedReadersViewModel = viewModel(key = "fil-suggestions-$SECTION",
        factory = SuggestedReadersViewModel.factory(SECTION))) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val send = viewModel::onAction

    Box(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = NrSpace.section)) {
            FollowingIntro(community)

            if (!state.failed && !(state.loaded && state.rows.isEmpty())) {
                Spacer(Modifier.height(NrLayout.sectionGap))
                SuggestionsSection(SuggestionsView(state.rows, state.busy, !state.loaded, SECTION), events(links, send))
            }
        }

        NrSnackbarHost(memberErrors(state.notices) { id -> send(SuggestedReadersAction.NoticeHandled(id)) },
            Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun FollowingIntro(community: () -> Unit) {
    val colors = MaterialTheme.colorScheme

    Column(Modifier.fillMaxWidth().padding(horizontal = NrSpace.xxl),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(NrSpace.xs)) {
        NrIcon(NrIconSpec(Icons.Outlined.PersonSearch, null), Modifier.size(NrSize.iconState),
            tint = colors.onSurfaceVariant)
        NrText(NrTextRole.Secondary, stringResource(com.novelrealm.mobile.R.string.feed_following_empty_message),
            Modifier.padding(top = NrSpace.sm),
            NrTextOptions(color = colors.onSurfaceVariant, textAlign = TextAlign.Center))
        NrButton(NrButtonSpec(
            stringResource(com.novelrealm.mobile.R.string.feed_view_community_label), NrButtonKind.Text,
        ), community)
    }
}

/** The carousel « Communauté » shows once among its posts, with four suggestions or more, until each is acted upon. */
@Composable
internal fun SuggestedReadersPanel(links: SuggestionLinks, modifier: Modifier = Modifier,
    viewModel: SuggestedReadersViewModel = viewModel(key = "fil-suggestions-$CAROUSEL",
        factory = SuggestedReadersViewModel.factory(CAROUSEL))) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    if (!state.shown()) return
    PersonCarousel(SuggestionsView(state.rows, state.busy), events(links, viewModel::onAction),
        modifier.padding(vertical = NrSpace.sm))
}

private fun SuggestedReaders.shown(): Boolean = loaded && !failed &&
    (rows.size >= CAROUSEL_MIN || touched.isNotEmpty()) && rows.any { it.member.id !in touched }

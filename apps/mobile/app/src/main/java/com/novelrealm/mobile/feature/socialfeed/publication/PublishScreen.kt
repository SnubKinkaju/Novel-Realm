package com.novelrealm.mobile.feature.socialfeed.publication

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.client.model.CreateSocialPostRequest
import com.novelrealm.mobile.core.designsystem.button.NrButton
import com.novelrealm.mobile.core.designsystem.button.NrButtonKind
import com.novelrealm.mobile.core.designsystem.button.NrButtonSpec
import com.novelrealm.mobile.core.designsystem.button.NrButtonStatus
import com.novelrealm.mobile.feature.socialfeed.interaction.PostAction
import com.novelrealm.mobile.feature.socialfeed.interaction.PostViewModel
import java.util.UUID

/**
 * « Publier dans le Fil » under the member's review: it publishes at once, with no dialog, then opens the post. The key
 * lives as long as the screen, so a second tap after a lost answer never posts twice.
 */
@Composable
internal fun PublishScreen(reviewId: Long, onOpen: (Long) -> Unit,
    model: PostViewModel = viewModel(key = "publish-review-$reviewId", factory = PostViewModel.Factory)) {
    val key by rememberSaveable(reviewId) { mutableStateOf(UUID.randomUUID().toString()) }
    val page by model.uiState.collectAsStateWithLifecycle()
    val published = page.published
    val label = when {
        published != null -> stringResource(com.novelrealm.mobile.R.string.feed_published_view_label)
        page.error != null -> stringResource(com.novelrealm.mobile.R.string.feed_publish_retry_label)
        else -> stringResource(com.novelrealm.mobile.R.string.feed_publish_to_feed_label)
    }

    val status = if (page.busy) NrButtonStatus.Loading else NrButtonStatus.Ready

    NrButton(NrButtonSpec(label, NrButtonKind.Text, status), {
        if (published != null) onOpen(published)
        else model.onAction(PostAction.Publish(key, CreateSocialPostRequest(reviewId = reviewId)))
    }, Modifier.fillMaxWidth().navigationBarsPadding())
}

package com.novelrealm.mobile.core.ui.discussion

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.button.NrButton
import com.novelrealm.mobile.core.designsystem.button.NrButtonKind
import com.novelrealm.mobile.core.designsystem.button.NrButtonSpec
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance

/** The notice of a comment the member deleted, while « Annuler » can still take it back. */
val COMMENT_REMOVED = UiText.Resource(R.string.ui_comment_removed_message)

@Composable
fun DiscussionError(message: String, modifier: Modifier = Modifier, onRetry: (() -> Unit)? = null) =
    materialAppearance().DiscussionError(message, modifier, onRetry)

@Composable
fun NrAppearance.DiscussionError(message: String, modifier: Modifier = Modifier, onRetry: (() -> Unit)? = null) {
    Column(modifier.fillMaxWidth().padding(vertical = NrSpace.sm)
        .semantics { liveRegion = LiveRegionMode.Polite }) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.error) {
            NrText(NrTextRole.Secondary, message)
        }

        if (onRetry != null) NrButton(NrButtonSpec(stringResource(R.string.common_retry), NrButtonKind.Text), onRetry,
            owner = this@DiscussionError)
    }
}

@Composable
fun CommentArrivals(count: Int, onShow: () -> Unit, modifier: Modifier = Modifier) {
    if (count == 0) return

    val label = pluralStringResource(R.plurals.ui_discussion_arrival_count, count, count)
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        NrButton(NrButtonSpec(label, NrButtonKind.Tonal, icon = Icons.Outlined.ArrowUpward), onShow,
            Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    }
}

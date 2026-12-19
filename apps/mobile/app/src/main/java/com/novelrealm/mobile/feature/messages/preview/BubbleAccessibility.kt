package com.novelrealm.mobile.feature.messages.preview

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.res.stringResource
import com.novelrealm.client.model.DirectMessageResponse
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.text.resolve
import com.novelrealm.mobile.core.ui.avatar.displayName
import com.novelrealm.mobile.feature.messages.bubble.BubbleItem

/** The localized sender name for accessibility descriptions. */
@Composable
@ReadOnlyComposable
internal fun BubbleItem.accessibilitySender(): String =
    if (mine) stringResource(R.string.messages_bubble_you_label) else peer.avatar().displayName()

/** The localized body read as part of the message's accessibility description. */
@Composable
@ReadOnlyComposable
internal fun DirectMessageResponse.accessibilityBody(): String =
    if (removed) stringResource(R.string.messages_bubble_removed_message) else preview().resolve()

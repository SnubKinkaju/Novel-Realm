package com.novelrealm.mobile.feature.review.rating

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.novelrealm.client.model.ReviewResponse
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.core.designsystem.theme.materialColors
import com.novelrealm.mobile.core.ui.avatar.AvatarIdentity
import com.novelrealm.mobile.core.ui.avatar.UserAvatar
import com.novelrealm.mobile.core.ui.avatar.displayName
import com.novelrealm.mobile.core.ui.date.dateLabel
import com.novelrealm.mobile.core.ui.date.rememberDateFormatter
import com.novelrealm.mobile.core.ui.discussion.SpoilerGuard

@Composable
internal fun ReviewRow(review: ReviewResponse, showBody: Boolean, modifier: Modifier = Modifier) {
    val author = AvatarIdentity.of(review.userId, review.pseudo, review.avatarUrl, review.authorDeleted)

    Column(modifier.fillMaxWidth().padding(horizontal = NrSpace.lg, vertical = NrSpace.md),
        verticalArrangement = Arrangement.spacedBy(NrSpace.sm)) {
        Row(horizontalArrangement = Arrangement.spacedBy(NrSpace.md), verticalAlignment = Alignment.CenterVertically) {
            UserAvatar(author, NrSize.iconState)
            Column(Modifier.weight(1f)) {
                NrText(NrTextRole.Item, author.displayName())
                CompositionLocalProvider(LocalContentColor provides materialColors().inkMuted) {
                    NrText(NrTextRole.Meta, dateLabel(review.createdAt, formatter = rememberDateFormatter()))
                }
            }

            RatingBar(review.rating)
        }

        ReviewBody(review, showBody)
    }
}

@Composable
private fun ReviewBody(review: ReviewResponse, showBody: Boolean) {
    val body = review.body?.takeIf { it.isNotBlank() } ?: return

    if (showBody) {
        NrText(NrTextRole.Body, body)

        return
    }

    var revealed by remember(review.id, review.updatedAt) { mutableStateOf(false) }

    SpoilerGuard(onReveal = { revealed = true }.takeUnless { revealed }) { NrText(NrTextRole.Body, body) }
}

package com.novelrealm.mobile.core.ui.avatar

import androidx.compose.foundation.clickable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.novelrealm.client.model.SocialActorResponse
import com.novelrealm.mobile.R

@Immutable
data class AvatarIdentity(
    val userId: Long?,
    val pseudo: String?,
    val avatarUrl: String?,
    val deleted: Boolean = false,
) {
    companion object {
        val Deleted = AvatarIdentity(null, null, null, deleted = true)

        fun of(id: Long?, pseudo: String?, avatarUrl: String?, deleted: Boolean): AvatarIdentity =
            if (deleted) Deleted else AvatarIdentity(id, pseudo, avatarUrl)
    }
}

val SocialActorResponse.identity: AvatarIdentity
    get() = AvatarIdentity.of(id, pseudo, avatarUrl, deleted)

@Composable
@ReadOnlyComposable
fun AvatarIdentity.displayName(): String =
    if (deleted) stringResource(R.string.common_deleted_account_label) else pseudo.orEmpty()

@Composable
@ReadOnlyComposable
fun Modifier.profileLink(identity: AvatarIdentity, open: () -> Unit): Modifier =
    if (identity.userId == null || identity.deleted) this
    else clickable(onClickLabel = stringResource(R.string.common_view_profile), onClick = open)

package com.novelrealm.mobile.core.ui.avatar

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import coil3.compose.AsyncImage
import com.novelrealm.mobile.core.designsystem.avatar.NrAvatar
import com.novelrealm.mobile.core.designsystem.avatar.NrAvatarSpec
import com.novelrealm.mobile.core.designsystem.icon.NrIcon
import com.novelrealm.mobile.core.designsystem.icon.NrIconSpec
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance
import com.novelrealm.mobile.core.network.resolveImageUrl
import java.util.Locale

internal val AvatarIdentity.colorKey get() = userId?.hashCode() ?: pseudo.orEmpty().lowercase(Locale.ROOT).hashCode()

/** The member's picture, on their colour while it loads, or their initial when they have none or it fails. */
@Composable
fun UserAvatar(identity: AvatarIdentity, size: Dp, modifier: Modifier = Modifier, owner: NrAppearance =
    materialAppearance()) {
    if (identity.deleted) {
        NrIcon(NrIconSpec(Icons.Filled.AccountCircle, size = size), modifier, tint = owner.colors.inkMuted)

        return
    }

    val url = resolveImageUrl(identity.avatarUrl)
    var failed by remember(url) { mutableStateOf(false) }

    val picture: @Composable (BoxScope.() -> Unit)? = url?.takeUnless { failed }?.let { image ->
        { AvatarPicture(image) { failed = true } }
    }

    owner.NrAvatar(NrAvatarSpec(identity.pseudo, identity.colorKey, size), modifier, picture)
}

@Composable
private fun BoxScope.AvatarPicture(url: String, onError: () -> Unit) =
    AsyncImage(url, null, Modifier.matchParentSize(), onError = { onError() }, contentScale = ContentScale.Crop)

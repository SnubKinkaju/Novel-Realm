package com.novelrealm.mobile.feature.profile.edit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.novelrealm.client.model.UserResponse
import com.novelrealm.mobile.core.data.account.ImageKind
import com.novelrealm.mobile.core.ui.profilecard.AvatarFrame
import com.novelrealm.mobile.core.ui.profilecard.AvatarPicture
import com.novelrealm.mobile.core.ui.profilecard.BannerPicture

private const val VEIL_ALPHA = 0.28f
private const val HINT_ALPHA = 0.9f
private const val ACTION_ALPHA = 0.45f

private val BANNER_HEIGHT = 170.dp
private val AVATAR_SIZE = 104.dp
private val AVATAR_OVERLAP = (-48).dp
private val REMOVE_PHOTO_OFFSET = (-44).dp
private val NO_REMOVE_BUTTON_GAP = 12.dp

@Composable
internal fun ProfileImageHeader(
    user: UserResponse,
    uploading: ImageKind?,
    onPick: (ImageKind) -> Unit,
    onRemove: (ImageKind) -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        BannerEditor(
            bannerUrl = user.bannerUrl,
            isUploading = uploading == ImageKind.BANNER,
            onPick = { onPick(ImageKind.BANNER) },
            onRemove = { onRemove(ImageKind.BANNER) },
        )

        AvatarEditor(
            user = user,
            isUploading = uploading == ImageKind.AVATAR,
            onPick = { onPick(ImageKind.AVATAR) },
        )

        if (user.avatarUrl != null) {
            TextButton(onClick = { onRemove(ImageKind.AVATAR) }, modifier = Modifier.offset(y = REMOVE_PHOTO_OFFSET)) {
                Text("Retirer la photo", color = MaterialTheme.colorScheme.error)
            }
        } else {
            Spacer(Modifier.height(NO_REMOVE_BUTTON_GAP))
        }
    }
}

@Composable
private fun BannerEditor(bannerUrl: String?, isUploading: Boolean, onPick: () -> Unit, onRemove: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(BANNER_HEIGHT)
            .clickable(onClick = onPick),
    ) {
        BannerPicture(bannerUrl = bannerUrl, contentDescription = "Bannière", modifier = Modifier.fillMaxSize())
        // A dark veil keeps the buttons readable on any image.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = VEIL_ALPHA)),
        )

        if (isUploading) {
            CircularProgressIndicator(color = Color.White, modifier = Modifier.align(Alignment.Center))
        } else {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp),
            ) {
                CircleAction(Icons.Filled.PhotoCamera, "Changer la bannière", onPick)

                if (bannerUrl != null) {
                    CircleAction(Icons.Filled.Delete, "Retirer la bannière", onRemove)
                }
            }
        }

        Text(
            text = "Touche la bannière pour la changer",
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = HINT_ALPHA),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 20.dp, bottom = 12.dp),
        )
    }
}

@Composable
private fun AvatarEditor(user: UserResponse, isUploading: Boolean, onPick: () -> Unit) {
    Box(modifier = Modifier.offset(y = AVATAR_OVERLAP)) {
        AvatarFrame(size = AVATAR_SIZE) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(onClick = onPick),
            ) {
                if (isUploading) {
                    CircularProgressIndicator(strokeWidth = 2.dp)
                } else {
                    AvatarPicture(avatarUrl = user.avatarUrl, pseudo = user.pseudo)
                }
            }
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(34.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary)
                .border(3.dp, MaterialTheme.colorScheme.background, CircleShape)
                .clickable(onClick = onPick),
        ) {
            Icon(
                Icons.Filled.PhotoCamera,
                contentDescription = "Changer la photo",
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(17.dp),
            )
        }
    }
}

@Composable
private fun CircleAction(icon: ImageVector, description: String, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = ACTION_ALPHA))
            .clickable(onClick = onClick),
    ) {
        Icon(icon, contentDescription = description, tint = Color.White, modifier = Modifier.size(20.dp))
    }
}

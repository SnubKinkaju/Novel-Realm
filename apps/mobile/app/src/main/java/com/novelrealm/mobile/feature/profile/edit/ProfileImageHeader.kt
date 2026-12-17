package com.novelrealm.mobile.feature.profile.edit

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.novelrealm.client.model.UserResponse
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.account.ImageKind
import com.novelrealm.mobile.core.designsystem.button.NrButtonStatus
import com.novelrealm.mobile.core.designsystem.button.NrIconButton
import com.novelrealm.mobile.core.designsystem.button.NrIconButtonSpec
import com.novelrealm.mobile.core.designsystem.button.NrIconKind
import com.novelrealm.mobile.core.designsystem.menu.NrMenu
import com.novelrealm.mobile.core.designsystem.menu.NrMenuItemSpec
import com.novelrealm.mobile.core.designsystem.menu.NrMenuSpec
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextOptions
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.core.network.resolveImageUrl
import com.novelrealm.mobile.core.ui.imagecrop.CROPPED_IMAGE_TYPE
import com.novelrealm.mobile.core.ui.imagecrop.CropTarget
import com.novelrealm.mobile.core.ui.imagecrop.ImageCropRequest
import com.novelrealm.mobile.core.ui.imagecrop.ImageCropper
import com.novelrealm.mobile.core.ui.profilecard.ProfileHeader
import com.novelrealm.mobile.core.ui.profilecard.ProfileHero
import com.novelrealm.mobile.core.ui.profilecard.ProfileHeroStyle
import com.novelrealm.mobile.core.ui.profilecard.profileBannerHeight

private const val AVATAR_OUTPUT_SIDE = 400
private const val BANNER_OUTPUT_WIDTH = 1500

private val LOCAL_SCHEMES = listOf("content://", "file://")

/** What the owner can do with a picture of the header: pick a new one, crop the one shown again, or remove it. */
internal data class ImageChoices(val pick: (ImageKind) -> Unit, val crop: (ImageKind) -> Unit,
    val remove: (ImageKind) -> Unit)

/** A picture in the cropper: its [kind], and [source], a local address or the path the server stores. */
internal data class ImageCropping(val kind: ImageKind, val source: String)

internal val imageCroppingSaver = Saver<ImageCropping?, List<String>>(
    save = { cropping -> cropping?.let { listOf(it.kind.name, it.source) } },
    restore = { (kind, source) -> ImageCropping(ImageKind.valueOf(kind), source) },
)

/** The header as members will see it, updated as the owner picks pictures and types a pseudo, before the save. */
@Composable
internal fun ProfileImageHeader(user: UserResponse, state: EditProfileUiState, accent: String?, choices: ImageChoices) {
    val style = ProfileHeroStyle(accent, bannerBadge = {
        ImageButton(ImageKind.BANNER, state, choices)
    }, avatarBadge = {
        ImageButton(ImageKind.AVATAR, state, choices)
    })

    val pseudo = state.draft.pseudo.trim().ifBlank { user.pseudo }
    val pictures = ProfileHeader(pseudo, state.shownImage(ImageKind.BANNER), state.shownImage(ImageKind.AVATAR))
    ProfileHero(pictures, style) {
        NrText(NrTextRole.Headline, pseudo, Modifier.padding(horizontal = NrSpace.lg),
            NrTextOptions(maxLines = 1, overflow = TextOverflow.Ellipsis))
    }
}

/** Without a picture the camera opens the photo picker at once; with one, it offers to change, crop or remove it. */
@Composable
private fun ImageButton(kind: ImageKind, state: EditProfileUiState, choices: ImageChoices) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val shown = state.shownImage(kind) != null
    val status = if (state.isSaving) NrButtonStatus.Disabled else NrButtonStatus.Ready
    val actions = listOf(
        NrMenuItemSpec(stringResource(kind.changeLabel), { choices.pick(kind) }, Icons.Outlined.PhotoLibrary),
        NrMenuItemSpec(stringResource(R.string.profile_crop_image_label), { choices.crop(kind) }, Icons.Outlined.Crop),
        NrMenuItemSpec(stringResource(kind.removeLabel), { choices.remove(kind) }, Icons.Outlined.Delete),
    )

    NrMenu(NrMenuSpec(expanded, actions), { expanded = false }) {
        NrIconButton(NrIconButtonSpec(stringResource(kind.changeLabel), Icons.Outlined.PhotoCamera,
            NrIconKind.Tonal, status), {
            if (shown) expanded = true else choices.pick(kind)
        })
    }
}

private val ImageKind.changeLabel: Int
    get() = when (this) {
        ImageKind.AVATAR -> R.string.profile_change_avatar_label
        ImageKind.BANNER -> R.string.profile_change_banner_label
    }

private val ImageKind.removeLabel: Int
    get() = when (this) {
        ImageKind.AVATAR -> R.string.profile_remove_avatar_label
        ImageKind.BANNER -> R.string.profile_remove_banner_label
    }

/** The avatar is cut to a circle, the banner to the shape the header gives it on this screen. */
@Composable
private fun cropTarget(kind: ImageKind): CropTarget = when (kind) {
    ImageKind.AVATAR -> CropTarget(1f, circle = true, outputWidth = AVATAR_OUTPUT_SIDE)
    ImageKind.BANNER -> {
        val width = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() }
        CropTarget(width / profileBannerHeight(NrSpace.none), circle = false, outputWidth = BANNER_OUTPUT_WIDTH)
    }
}

/** The cropped picture waits for the save as a picked one did, with the [ImageCropping.source] to crop it again. */
@Composable
internal fun ProfileImageCropper(cropping: ImageCropping, onPick: (PickedImage) -> Unit, onClose: () -> Unit) {
    val source = if (LOCAL_SCHEMES.any(cropping.source::startsWith)) cropping.source
        else resolveImageUrl(cropping.source) ?: cropping.source
    val request = ImageCropRequest(source, cropTarget(cropping.kind))

    ImageCropper(request, { cropped ->
        onPick(PickedImage(cropped.bytes, CROPPED_IMAGE_TYPE, cropped.preview, cropping.source))
    }, onClose)
}

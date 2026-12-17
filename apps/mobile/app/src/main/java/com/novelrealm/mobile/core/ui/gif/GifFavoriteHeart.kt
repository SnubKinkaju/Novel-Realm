package com.novelrealm.mobile.core.ui.gif

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.NonRestartableComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.novelrealm.client.model.GifResponse
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.color.NrPigment
import com.novelrealm.mobile.core.designsystem.haptics.rememberNrHaptics
import com.novelrealm.mobile.core.designsystem.icon.NrIcon
import com.novelrealm.mobile.core.designsystem.icon.NrIconSpec
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSocialGeometry
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.theme.NrSharedTokens

/** The size of the heart, that of the approved picker mockup, which the kit has no token for. */
private val HeartSize = NrSocialGeometry.heart
private val BadgeSize = NrSize.iconInline + NrSpace.hair
private val BadgeInset = NrSpace.xs + NrSpace.hair

@StringRes
fun favoriteLabel(favorite: Boolean): Int =
    if (favorite) R.string.common_remove_favorite else R.string.ui_gif_add_favorite_label

/**
 * The favourite GIFs of the reader. A GIF counts by the provider's id, or by its URL: a GIF saved from a message
 * before messages kept the provider's id has a key of its own, and the picker shows the same GIF under its id.
 */
data class GifFavoriteSet(private val favorites: List<GifResponse> = emptyList()) {
    private val ids = favorites.mapTo(HashSet()) { it.id }
    private val urls = favorites.mapNotNullTo(HashSet()) { it.url.ifBlank { null } }

    val size: Int get() = favorites.size

    operator fun contains(gif: GifResponse): Boolean = gif.id in ids || gif.url.isNotBlank() && gif.url in urls
}

/** The heart of one GIF: whether the reader keeps it, and the tap that adds it or takes it out. */
data class GifHeart(val favorite: Boolean, val onToggle: () -> Unit)

/** The favourites of the reader and where a tap on a heart goes, for every GIF of a list of messages. */
data class GifFavoriteHearts(val favorites: GifFavoriteSet, val onToggle: (GifResponse) -> Unit) {
    /** The heart of [gif]; null without a GIF, or for one the favourites cannot keep, which has no key. */
    fun heartOf(gif: GifResponse?): GifHeart? =
        gif?.takeIf { it.id.isNotBlank() }?.let { saved -> GifHeart(saved in favorites) { onToggle(saved) } }
}

/**
 * A small heart on a dark scrim, which reads on any GIF, light or dark: filled in the accent once the GIF is a
 * favourite, outlined otherwise. The scrim is dark in both themes: in the light one, the heart takes the light tone of
 * the accent, which the dark one has as its own.
 */
@NonRestartableComposable
@Composable
fun GifHeartBadge(favorite: Boolean, dark: Boolean, modifier: Modifier = Modifier) {
    HeartBadge(favorite, dark, null, modifier)
}

/** The heart in the corner of a GIF of a message, with the whole touch target around it; a tap toggles at once. */
@Composable
fun GifHeartButton(heart: GifHeart, dark: Boolean, modifier: Modifier = Modifier) {
    val haptics = rememberNrHaptics()
    val label = stringResource(favoriteLabel(heart.favorite))
    val source = remember { MutableInteractionSource() }

    Box(
        modifier = modifier.size(NrSize.touch)
            .clickable(interactionSource = source, indication = null, role = Role.Button) {
                haptics.tick()
                heart.onToggle()
            }
            .semantics { contentDescription = label },
        contentAlignment = Alignment.TopEnd,
    ) {
        HeartBadge(heart.favorite, dark, source)
    }
}

// The ripple of a tap shows on the badge alone, not on the larger touch target around it.
@Composable
private fun HeartBadge(favorite: Boolean, dark: Boolean, source: MutableInteractionSource?,
    modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val tint = when {
        !favorite -> NrPigment.white
        dark -> colors.primary
        else -> colors.inversePrimary
    }

    val ripple = source?.let { Modifier.indication(it, ripple()) } ?: Modifier

    Box(modifier.padding(BadgeInset).size(BadgeSize).clip(NrShape.circle)
        .background(NrPigment.black.copy(alpha = NrSharedTokens.Opacity.scrim)).then(ripple),
        contentAlignment = Alignment.Center) {
        NrIcon(NrIconSpec(if (favorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder, null),
            Modifier.size(HeartSize), tint = tint)
    }
}

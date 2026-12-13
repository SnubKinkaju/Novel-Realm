package com.novelrealm.mobile.feature.socialfeed.composer

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import coil3.compose.AsyncImage
import com.novelrealm.mobile.core.data.composer.DraftCard
import com.novelrealm.mobile.core.data.composer.DraftImage
import com.novelrealm.mobile.core.designsystem.placeholder.NrSkeletonBlock
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrLayout
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance
import com.novelrealm.mobile.core.ui.activity.MediaGrid
import com.novelrealm.mobile.core.ui.activity.imagesRatio
import java.io.File

/** What the draft carries: its card, which La Forge edits on a tap, or its images, as the Fil will lay them out. */
@Composable
internal fun ComposerAttachment(state: ComposerUiState, navigation: ComposerNavigation, send: (ComposerAction) -> Unit,
    modifier: Modifier = Modifier) {
    val card = state.draft.card

    when {
        card != null -> AttachedCard(card, navigation, { send(ComposerAction.RemoveCard) }, modifier)
        state.draft.images.isNotEmpty() -> AttachedImages(state.draft.images, modifier) {
            send(ComposerAction.RemoveImage(it))
        }
        state.encoding -> NrSkeletonBlock(modifier.aspectRatio(GRID_RATIO).clip(NrShape.medium))
    }
}

/** The card as La Forge prints it, 220 dp tall at its ratio, printed again on the way back from La Forge. */
@Composable
private fun AttachedCard(card: DraftCard, navigation: ComposerNavigation, remove: () -> Unit,
    modifier: Modifier = Modifier) {
    var printed by remember(card) { mutableStateOf<ImageBitmap?>(null) }
    var returns by remember { mutableIntStateOf(0) }

    LifecycleResumeEffect(Unit) {
        returns++
        onPauseOrDispose {}
    }

    LaunchedEffect(card, returns) {
        printed = navigation.printCard(card.passage, card.quoteId, CARD_WIDTH_PX)?.asImageBitmap()
    }

    val image = printed
    val ratio = image?.let { it.width.toFloat() / it.height } ?: CARD_RATIO

    Box(modifier.height(CARD_HEIGHT).aspectRatio(ratio).clip(NrShape.medium)
        .border(NrLayout.hairline, materialAppearance().colors.outline, NrShape.medium)
        .clickable(onClickLabel = stringResource(com.novelrealm.mobile.R.string.feed_edit_card_description)) {
            navigation.editCard(card.quoteId, card.passage)
        }) {
        if (image == null) NrSkeletonBlock(Modifier.fillMaxSize())
        else Image(image, stringResource(com.novelrealm.mobile.R.string.feed_post_image_description),
            Modifier.fillMaxSize(), contentScale = ContentScale.Crop)

        RemoveBadge(stringResource(com.novelrealm.mobile.R.string.feed_remove_card_description), remove)
    }
}

@Composable
private fun AttachedImages(images: List<DraftImage>, modifier: Modifier = Modifier, remove: (Int) -> Unit) {
    MediaGrid(imagesRatio(images.map { it.width to it.height }), images.size, modifier) { index, place ->
        Box(place) {
            AsyncImage(File(images[index].path), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            RemoveBadge(stringResource(com.novelrealm.mobile.R.string.feed_remove_image_description, index + 1)) {
                remove(index)
            }
        }
    }
}

/** The small « × » on an attachment's corner: a dark disc on the media, as X draws it. */
@Composable
private fun BoxScope.RemoveBadge(label: String, onClick: () -> Unit) {
    val colors = materialAppearance().colors

    Box(Modifier.align(Alignment.TopEnd).padding(BADGE_MARGIN).size(BADGE).clip(NrShape.circle)
        .background(colors.overlay).clickable(onClickLabel = label, onClick = onClick), Alignment.Center) {
        Icon(Icons.Outlined.Close, label, Modifier.size(NrSize.iconMeta), tint = colors.onMedia)
    }
}

private val CARD_HEIGHT = 220.dp
private const val CARD_WIDTH_PX = 600
private const val CARD_RATIO = 4f / 5f
private const val GRID_RATIO = 4f / 3f
private val BADGE = 28.dp
private val BADGE_MARGIN = NrSpace.xs + NrSpace.hair

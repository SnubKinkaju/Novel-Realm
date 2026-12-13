package com.novelrealm.mobile.core.ui.composer

import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import com.novelrealm.client.model.GifResponse
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.button.NrIconButton
import com.novelrealm.mobile.core.designsystem.button.NrIconButtonSpec
import com.novelrealm.mobile.core.designsystem.button.NrIconKind
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.ui.gif.AnimatedGif
import com.novelrealm.mobile.core.ui.gif.GifSource
import com.novelrealm.mobile.core.ui.gif.gifAspectRatio

private const val MIN_RATIO = 0.6f
private const val MAX_RATIO = 2f

@Composable
fun AttachedGifPreview(gif: GifResponse, onRemove: () -> Unit, modifier: Modifier = Modifier) {
    val ratio = gifAspectRatio(gif.width, gif.height).coerceIn(MIN_RATIO, MAX_RATIO)
    val colors = MaterialTheme.colorScheme

    Box(modifier) {
        Box(Modifier.height(NrSize.expandedBar).aspectRatio(ratio)
            .clip(NrShape.medium).background(colors.surfaceVariant)) {
            AnimatedGif(GifSource(gif.url, gif.previewUrl.ifBlank { gif.url }),
                stillDescription = stringResource(R.string.ui_composer_gif_description))
        }

        NrIconButton(
            NrIconButtonSpec(stringResource(R.string.ui_composer_remove_gif_description), Icons.Filled.Close,
                NrIconKind.Tonal), onRemove,
            Modifier.align(Alignment.TopEnd))
    }
}

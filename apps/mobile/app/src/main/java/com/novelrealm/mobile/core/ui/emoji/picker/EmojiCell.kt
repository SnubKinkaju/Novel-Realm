package com.novelrealm.mobile.core.ui.emoji.picker

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import com.novelrealm.mobile.core.designsystem.color.NrPigment
import com.novelrealm.mobile.core.designsystem.haptics.rememberNrHaptics
import com.novelrealm.mobile.core.designsystem.motion.rememberReducedMotion
import com.novelrealm.mobile.core.designsystem.spacing.NrEmojiGeometry
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextOptions
import com.novelrealm.mobile.core.designsystem.text.NrTextRole
import com.novelrealm.mobile.core.designsystem.text.NrEmojiType
import com.novelrealm.mobile.core.designsystem.theme.NrSharedTokens.Opacity
import com.novelrealm.mobile.core.ui.emoji.palette.EmojiChoice

private const val PRESSED_SCALE = 1.15f
private const val VARIANT_MARK_ALPHA = 0.4f
private val CellInset = NrSpace.hair
private val VariantMarkSize = NrEmojiGeometry.mark

/**
 * One emoji of the picker. A tap picks it; a long press on an emoji that has skin tones opens them, and the tone picked
 * stays the reader's for that emoji. A small triangle in the corner marks the emoji that have tones.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun EmojiCell(choice: EmojiChoice, actions: EmojiGridActions, modifier: Modifier = Modifier) {
    var tonesOpen by remember { mutableStateOf(false) }
    val haptics = rememberNrHaptics()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed && !rememberReducedMotion()) PRESSED_SCALE else 1f, label = "cell")
    val toned = choice.variants.isNotEmpty()

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .aspectRatio(1f)
            .padding(CellInset)
            .background(cellFill(choice.emoji in actions.selected, pressed), CircleShape)
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClickLabel = choice.name,
                onLongClick = if (toned) {
                    {
                        haptics.longPress()
                        tonesOpen = true
                    }
                } else null,
                onClick = { actions.onPick(choice.emoji) },
            ),
    ) {
        NrText(NrTextRole.Inherit, choice.emoji, Modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        }, NrTextOptions(style = NrEmojiType.picker))

        if (toned) VariantMark(Modifier.align(Alignment.BottomEnd))

        if (tonesOpen) {
            SkinTonePopup(choice, onPick = { variant ->
                tonesOpen = false
                actions.onTone(choice.base, variant)
                actions.onPick(variant)
            }, onDismiss = { tonesOpen = false })
        }
    }
}

@Composable
@ReadOnlyComposable
private fun cellFill(selected: Boolean, pressed: Boolean): Color = when {
    selected -> MaterialTheme.colorScheme.primaryContainer
    pressed -> MaterialTheme.colorScheme.onSurface.copy(alpha = Opacity.hover)
    else -> NrPigment.transparent
}

@Composable
private fun VariantMark(modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = VARIANT_MARK_ALPHA)

    Box(modifier.padding(CellInset).size(VariantMarkSize).drawBehind {
        val corner = Path().apply {
            moveTo(size.width, 0f)
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        }

        drawPath(corner, color)
    })
}

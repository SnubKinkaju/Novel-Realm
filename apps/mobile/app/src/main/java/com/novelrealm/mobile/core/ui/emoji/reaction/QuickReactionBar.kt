package com.novelrealm.mobile.core.ui.emoji.reaction

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.haptics.NrHaptics
import com.novelrealm.mobile.core.designsystem.haptics.rememberNrHaptics
import com.novelrealm.mobile.core.designsystem.motion.rememberReducedMotion
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.ui.emoji.palette.QUICK_REACTION_COUNT
import com.novelrealm.mobile.core.ui.emoji.palette.ReactionPalette
import com.novelrealm.mobile.core.ui.emoji.palette.ReactionTarget
import kotlinx.coroutines.delay

private const val PRESSED_SCALE = 1.3f
private const val ENTRANCE_SCALE = 0.3f
private const val ENTRANCE_STAGGER_MILLIS = 25L
private const val POP_DAMPING = 0.6f
private const val POP_STIFFNESS = 500f
private const val BORDER_ALPHA = 0.4f

private val BarMinHeight = 52.dp
private val BarPadding = 6.dp
private val SlotSize = 44.dp
private val MoreSize = 34.dp
private val BadgePadding = 5.dp
private val BarShadow = 8.dp
private val BarBorder = 0.5.dp
private val QuickGlyphStyle = TextStyle(fontSize = 30.sp, lineHeight = 30.sp)

/** One slot of the quick bar: an emoji, its count in tally mode, and whether the reader put it. */
@Immutable
internal data class QuickSlot(val emoji: String, val name: String, val count: Long?, val mine: Boolean)

/**
 * The emoji of the quick bar: the reader's most used, or in tally mode the reactions of the target first with their
 * counts, then the reader's most used up to six.
 */
internal fun quickSlots(palette: ReactionPalette, target: ReactionTarget): List<QuickSlot> {
    val selected = target.selected
    val tallies = if (target.tally) {
        target.reactions.map { QuickSlot(it.emoji, palette.nameOf(it.emoji), it.count, it.mine) }
    } else {
        emptyList()
    }

    val shown = tallies.mapTo(mutableSetOf()) { it.emoji }
    val frequent = palette.frequent.filter { it.emoji !in shown }
        .take((QUICK_REACTION_COUNT - tallies.size).coerceAtLeast(0))
        .map { QuickSlot(it.emoji, it.name, null, it.emoji in selected) }

    return tallies + frequent
}

/**
 * The quick reactions, the same over a paragraph, a comment and a message: a floating pill of large emoji, the reader's
 * most used first, and a "+" towards the full picker. The order is read once, so that it never moves under the finger.
 */
@Composable
fun QuickReactionStrip(palette: ReactionPalette, target: ReactionTarget, onMore: () -> Unit,
    modifier: Modifier = Modifier) {
    val slots = remember { quickSlots(palette, target) }
    val haptics = rememberNrHaptics()
    val colors = MaterialTheme.colorScheme

    Surface(
        shape = CircleShape,
        color = colors.surfaceContainerHighest,
        shadowElevation = BarShadow,
        border = BorderStroke(BarBorder, colors.outlineVariant.copy(alpha = BORDER_ALPHA)),
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.heightIn(min = BarMinHeight).padding(horizontal = BarPadding),
        ) {
            Row(Modifier.weight(1f, fill = false).horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically) {
                slots.forEachIndexed { index, slot ->
                    QuickSlotButton(slot, index) { pickSlot(slot, haptics, palette, target) }
                }
            }

            MoreButton(slots.size, onMore)
        }
    }
}

/** A tap on a slot: a tick to take a reaction back, a confirm to add one, which counts towards the usual emoji. */
private fun pickSlot(slot: QuickSlot, haptics: NrHaptics, palette: ReactionPalette, target: ReactionTarget) {
    if (slot.mine) haptics.tick() else haptics.confirm()

    if (!slot.mine) palette.events.onUse(slot.emoji)
    target.onPick(slot.emoji)
}

@Composable
private fun QuickSlotButton(slot: QuickSlot, index: Int, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press by animateFloatAsState(if (pressed) PRESSED_SCALE else 1f, label = "quickPress")
    val entrance = rememberStaggeredEntrance(index)
    val description = if (slot.mine) R.string.ui_reaction_remove_description else R.string.ui_reaction_add_description
    val label = stringResource(description, slot.name)

    Box(
        modifier = Modifier
            .clickable(interaction, indication = null, onClick = onClick)
            .semantics {
                contentDescription = label
                role = Role.Button
            },
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(SlotSize)
                .graphicsLayer {
                    scaleX = entrance * press
                    scaleY = entrance * press
                    alpha = entrance.coerceIn(0f, 1f)
                }
                .background(slotFill(slot.mine), CircleShape),
        ) {
            Text(slot.emoji, style = QuickGlyphStyle)
        }

        slot.count?.let { count -> CountBadge(count, slot.mine, Modifier.align(Alignment.BottomEnd)) }
    }
}

/** The count of a reaction the message already has, a badge on the corner of its slot so that the bar keeps one row. */
@Composable
private fun CountBadge(count: Long, mine: Boolean, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme

    Text(
        count.toString(),
        style = MaterialTheme.typography.labelSmall,
        color = if (mine) colors.onPrimary else colors.onSurface,
        modifier = modifier
            .background(if (mine) colors.primary else colors.surfaceContainerHigh, CircleShape)
            .padding(horizontal = BadgePadding),
    )
}

@Composable
@ReadOnlyComposable
private fun slotFill(mine: Boolean): Color = if (mine) MaterialTheme.colorScheme.primaryContainer else Color.Transparent

@Composable
private fun MoreButton(index: Int, onMore: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val entrance = rememberStaggeredEntrance(index)

    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(SlotSize)) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .graphicsLayer {
                    scaleX = entrance
                    scaleY = entrance
                }
                .size(MoreSize)
                .background(colors.surfaceContainerHigh, CircleShape)
                .clickable(role = Role.Button, onClick = onMore),
        ) {
            Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.ui_reactions_more_description),
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(NrSize.iconInline))
        }
    }
}

/** Each emoji pops in a little after the one before it, as the reaction bars of Messenger and Facebook. */
@Composable
private fun rememberStaggeredEntrance(index: Int): Float {
    val reducedMotion = rememberReducedMotion()
    val scale = remember { Animatable(if (reducedMotion) 1f else ENTRANCE_SCALE) }

    LaunchedEffect(scale) {
        delay(index * ENTRANCE_STAGGER_MILLIS)
        scale.animateTo(1f, spring(dampingRatio = POP_DAMPING, stiffness = POP_STIFFNESS))
    }

    return scale.value
}

package com.novelrealm.mobile.feature.quote.forge

import android.content.res.Configuration
import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.novelrealm.mobile.core.data.cardprint.arrangement.CardArrangement
import com.novelrealm.mobile.core.data.cardprint.artwork.BackdropCache
import com.novelrealm.mobile.core.data.cardprint.artwork.BlurArea
import com.novelrealm.mobile.core.data.cardprint.drafting.CardEdit
import com.novelrealm.mobile.core.data.cardprint.printing.CardFit
import com.novelrealm.mobile.core.data.quotecard.CardLayer
import com.novelrealm.mobile.core.data.quotecard.CardRatio
import com.novelrealm.mobile.core.data.quotecard.LayerPlacement
import com.novelrealm.mobile.core.designsystem.button.NrButtonStatus
import com.novelrealm.mobile.core.designsystem.button.NrIconButton
import com.novelrealm.mobile.core.designsystem.button.NrIconButtonSpec
import com.novelrealm.mobile.core.designsystem.editor.NrDestination
import com.novelrealm.mobile.core.designsystem.editor.NrDestinationSpec
import com.novelrealm.mobile.core.designsystem.haptics.rememberNrHaptics
import com.novelrealm.mobile.core.designsystem.motion.NrMotion
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
import com.novelrealm.mobile.core.designsystem.theme.NrSharedTokens.Duration
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val SIDE_COLUMN = 360.dp
private val WIDE = 600.dp
private val HINT_DOT = NrSpace.xs + NrSpace.hair

/** The zones of the forge, each drawn by the screen into the modifier the frame gives it. */
internal data class ForgeSlots(
    val ambient: @Composable (Modifier) -> Unit,
    val topBar: @Composable (Modifier) -> Unit,
    val stage: @Composable (Modifier) -> Unit,
    val lane: @Composable (Modifier) -> Unit,
    val dock: @Composable (Modifier) -> Unit,
    val rewrite: @Composable (Modifier) -> Unit,
    val notices: @Composable (Modifier) -> Unit,
)

/**
 * The frame of the forge: the top bar, the card's stage taking every free dp, then the lane and the dock. While the
 * words are written, the row over the keyboard takes the place of the lane and the dock, and the top bar folds away
 * to leave its room to the card, both moving with [motion]. On a wide window the lane and the dock stand in a column
 * beside the stage.
 */
@Composable
internal fun ForgeFrame(slots: ForgeSlots, rewriting: Boolean, motion: NrMotion, modifier: Modifier = Modifier) {
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    BoxWithConstraints(modifier.fillMaxSize()) {
        val wide = maxWidth >= WIDE || landscape
        slots.ambient(Modifier.fillMaxSize())

        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(
            WindowInsetsSides.Top + WindowInsetsSides.Horizontal))) {
            AnimatedVisibility(!rewriting, enter = expandVertically(motion.effect()) + fadeIn(motion.effect()),
                exit = shrinkVertically(motion.effect()) + fadeOut(motion.effect())) {
                slots.topBar(Modifier.fillMaxWidth().height(NrSize.row))
            }

            if (wide) WideBody(slots, rewriting, Modifier.weight(1f)) else NarrowBody(slots, rewriting, motion)
        }

        slots.notices(Modifier.align(Alignment.BottomCenter).padding(bottom = if (rewriting) 0.dp else NrSize.bar)
            .windowInsetsPadding(WindowInsets.navigationBars))
    }
}

@Composable
private fun ColumnScope.NarrowBody(slots: ForgeSlots, rewriting: Boolean, motion: NrMotion) {
    slots.stage(Modifier.fillMaxWidth().weight(1f).padding(horizontal = NrSpace.lg, vertical = NrSpace.md))

    AnimatedContent(rewriting, transitionSpec = {
        fadeIn(motion.effect()) togetherWith fadeOut(motion.effect(Duration.fast))
    }, label = "bottom") { typing ->
        if (typing) {
            slots.rewrite(Modifier.fillMaxWidth().imePadding())
        } else {
            Column {
                slots.lane(Modifier.fillMaxWidth().height(NrSize.twoLineRow))
                slots.dock(Modifier.fillMaxWidth().height(NrSize.bar))
                Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
            }
        }
    }
}

@Composable
private fun WideBody(slots: ForgeSlots, rewriting: Boolean, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth()) {
        slots.stage(Modifier.weight(1f).fillMaxHeight().padding(horizontal = NrSpace.lg, vertical = NrSpace.md))
        Column(Modifier.width(SIDE_COLUMN).fillMaxHeight().imePadding(), verticalArrangement =
            Arrangement.Bottom) {
            if (rewriting) {
                slots.rewrite(Modifier.fillMaxWidth())
            } else {
                slots.lane(Modifier.fillMaxWidth().height(NrSize.twoLineRow))
                slots.dock(Modifier.fillMaxWidth().height(NrSize.bar))
            }

            Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
        }
    }
}

/**
 * The room around the card: its picture blurred under the night, so that the card is the only saturated thing. It
 * dims further while the words are written, [dim], as a story editor dims its canvas. The blur is made once per
 * picture and size off the main thread, a few pixels the room scales up, the last one staying until the next is ready.
 */
@Composable
internal fun ForgeAmbient(picture: Bitmap?, appearance: NrAppearance, dim: Boolean, modifier: Modifier = Modifier) {
    val colors = appearance.colors
    val veil = animateFloatAsState(if (dim) 1f else 0f, appearance.motion.effect(), label = "veil")
    var size by remember { mutableStateOf(IntSize.Zero) }
    val room by rememberRoom(picture, size)

    Box(modifier.background(colors.canvas).onSizeChanged { size = it }) {
        room?.let { image ->
            Image(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Box(Modifier.fillMaxSize().background(colors.overlay))
        }

        Box(Modifier.fillMaxSize().graphicsLayer { alpha = veil.value }.background(colors.scrim))
    }
}

/** The blur of [picture] for a room of [size], null without a picture; the cache lives as long as the room. */
@Composable
private fun rememberRoom(picture: Bitmap?, size: IntSize,
    worker: CoroutineDispatcher = Dispatchers.Default): State<ImageBitmap?> {
    val cache = remember { BackdropCache() }
    val radius = with(LocalDensity.current) { NrSpace.hero.roundToPx() }

    return produceState<ImageBitmap?>(null, picture, size, radius) {
        if (picture == null) {
            value = null
        } else if (size != IntSize.Zero) {
            value = withContext(worker) {
                cache.picture(picture, BlurArea(radius, size.width.toFloat(), size.height.toFloat(), averaged = true))
                    .asImageBitmap()
            }
        }
    }
}

/** The ratio of the card, whether a story would hold its text better, and the change a tap makes. */
internal data class RatioModel(val ratio: CardRatio, val hint: Boolean, val next: CardEdit.Ratio)

/** What the top bar shows of the state. */
internal data class TopBarModel(val canUndo: Boolean, val canRedo: Boolean, val ratio: RatioModel,
    val canShare: Boolean, val save: SaveStatus)

internal fun ForgeUiState.topBar(): TopBarModel {
    val fit = fit
    val ratio = card?.ratio ?: CardRatio.PORTRAIT
    val hint = ratio != CardRatio.STORY && fit != null && fit != CardFit.Fits && fit.storyFits
    val next = CardEdit.Ratio(CardRatio.entries[(ratio.ordinal + 1) % CardRatio.entries.size], pinnedLayout())

    return TopBarModel(canUndo, canRedo, RatioModel(ratio, hint, next), canShare, save)
}

/** Once a finger moved a block, every block pinned where the stage shows it; none while it shows the whole text. */
private fun ForgeUiState.pinnedLayout(): Map<CardLayer, LayerPlacement>? {
    val card = card?.takeIf { it.layout.isNotEmpty() }
    val scene = scenes.current?.scene

    if (card == null || scene == null || stageRequest(card).whole) return null

    return CardArrangement.pinned(scene.layers.associate { it.layer to it.placed }, scene.arrangement.safe)
}

/**
 * Close, undo and redo on one side; on the other the ratio of the card, "Enregistrer" and "Partager", the only filled
 * control of the screen, each an icon over a short label so that the bar holds on one line on a phone 360 dp wide.
 */
@Composable
internal fun ForgeTopBar(model: TopBarModel, onAction: (ForgeAction) -> Unit, onClose: () -> Unit,
    modifier: Modifier = Modifier) {
    val history by animateFloatAsState(if (model.canUndo || model.canRedo) 1f else 0f, label = "history")

    Row(modifier.padding(horizontal = NrSpace.xs), verticalAlignment = Alignment.CenterVertically) {
        NrIconButton(NrIconButtonSpec("Fermer", Icons.Outlined.Close), onClose)
        NrIconButton(NrIconButtonSpec("Annuler", Icons.AutoMirrored.Outlined.Undo, state = status(model.canUndo)),
            { onAction(ForgeAction.History(back = true)) }, Modifier.alpha(history))
        NrIconButton(NrIconButtonSpec("Rétablir", Icons.AutoMirrored.Outlined.Redo, state = status(model.canRedo)),
            { onAction(ForgeAction.History(back = false)) }, Modifier.alpha(history))
        Spacer(Modifier.weight(1f))
        Row(Modifier.padding(end = NrSpace.xs), Arrangement.spacedBy(NrSpace.sm)) {
            RatioChip(model.ratio, onAction)
            SaveButton(model.save, onAction)
            NrDestination(NrDestinationSpec("Partager", Icons.Outlined.Share, enabled = model.canShare,
                compact = true, accent = true), { onAction(ForgeAction.Tool(ForgeTool.PARTAGE)) })
        }
    }
}

/** "Enregistrer" while the card has changes not saved, a spinner while it is written, then a check, "Enregistrée". */
@Composable
private fun SaveButton(save: SaveStatus, onAction: (ForgeAction) -> Unit) {
    val haptics = rememberNrHaptics()
    var previous by remember { mutableStateOf(save) }
    val saved = save == SaveStatus.SAVED

    LaunchedEffect(save) {
        if (saved && previous == SaveStatus.SAVING) haptics.confirm()

        previous = save
    }

    NrDestination(NrDestinationSpec(if (saved) "Enregistrée" else "Enregistrer",
        if (saved) Icons.Outlined.Check else Icons.Outlined.Save, busy = save == SaveStatus.SAVING, compact = true),
        { onAction(ForgeAction.Save) }, Modifier.semantics {
            stateDescription = if (saved) "Carte enregistrée" else "Modifications non enregistrées"
        })
}

@Composable
private fun RatioChip(model: RatioModel, onAction: (ForgeAction) -> Unit) {
    val accent = MaterialTheme.colorScheme.primary

    Box {
        NrDestination(NrDestinationSpec(model.ratio.label, Icons.Outlined.AspectRatio, compact = true),
            { onAction(ForgeAction.Edit(model.next)) })

        if (model.hint) {
            Box(Modifier.align(Alignment.TopEnd).padding(NrSpace.xs).size(HINT_DOT)
                .background(accent, NrShape.circle))
        }
    }
}

private fun status(ready: Boolean) = if (ready) NrButtonStatus.Ready else NrButtonStatus.Disabled

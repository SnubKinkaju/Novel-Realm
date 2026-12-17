package com.novelrealm.mobile.feature.quote.forge

import android.content.res.Configuration
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.cardprint.arrangement.CardArrangement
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
import com.novelrealm.mobile.core.designsystem.spacing.NrReadingGeometry
import com.novelrealm.mobile.core.designsystem.spacing.NrSize
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.theme.NrSharedTokens.Duration

private val SIDE_COLUMN = NrReadingGeometry.sideColumn
private val WIDE = NrReadingGeometry.widePage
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

        slots.notices(Modifier.align(Alignment.BottomCenter)
            .padding(bottom = if (rewriting) NrSpace.none else NrSize.bar)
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
    val closeLabel = stringResource(R.string.common_close)
    val undoLabel = stringResource(R.string.common_undo)
    val redoLabel = stringResource(R.string.quote_forge_redo_label)
    val shareLabel = stringResource(R.string.common_share)

    Row(modifier.padding(horizontal = NrSpace.xs), verticalAlignment = Alignment.CenterVertically) {
        NrIconButton(NrIconButtonSpec(closeLabel, Icons.Outlined.Close), onClose)
        NrIconButton(NrIconButtonSpec(undoLabel, Icons.AutoMirrored.Outlined.Undo, state = status(model.canUndo)),
            { onAction(ForgeAction.History(back = true)) }, Modifier.alpha(history))
        NrIconButton(NrIconButtonSpec(redoLabel, Icons.AutoMirrored.Outlined.Redo, state = status(model.canRedo)),
            { onAction(ForgeAction.History(back = false)) }, Modifier.alpha(history))
        Spacer(Modifier.weight(1f))
        Row(Modifier.padding(end = NrSpace.xs), Arrangement.spacedBy(NrSpace.sm)) {
            RatioChip(model.ratio, onAction)
            SaveButton(model.save, onAction)
            NrDestination(NrDestinationSpec(shareLabel, Icons.Outlined.Share, enabled = model.canShare,
                compact = true, accent = true), { onAction(ForgeAction.Tool(ForgeTool.PARTAGE)) })
        }
    }
}

/** The Save label while the card has unsaved changes, then a spinner while it is written, then the Saved label. */
@Composable
private fun SaveButton(save: SaveStatus, onAction: (ForgeAction) -> Unit) {
    val haptics = rememberNrHaptics()
    var previous by remember { mutableStateOf(save) }
    val saved = save == SaveStatus.SAVED
    val savedLabel = stringResource(R.string.quote_forge_save_saved_label)
    val saveLabel = stringResource(R.string.common_save)
    val savedState = stringResource(R.string.quote_forge_save_saved_state)
    val unsavedState = stringResource(R.string.quote_forge_save_unsaved_state)

    SideEffect(save) {
        if (saved && previous == SaveStatus.SAVING) haptics.confirm()

        previous = save
    }

    NrDestination(NrDestinationSpec(if (saved) savedLabel else saveLabel,
        if (saved) Icons.Outlined.Check else Icons.Outlined.Save, busy = save == SaveStatus.SAVING, compact = true),
        { onAction(ForgeAction.Save) }, Modifier.semantics {
            stateDescription = if (saved) savedState else unsavedState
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

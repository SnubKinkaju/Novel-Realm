package com.novelrealm.mobile.feature.quote.forge

import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesomeMosaic
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.OpenWith
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.core.designsystem.editor.NrToolDock
import com.novelrealm.mobile.core.designsystem.editor.NrToolItem
import com.novelrealm.mobile.core.designsystem.editor.NrToolLane
import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.haptics.rememberNrHaptics
import com.novelrealm.mobile.core.designsystem.motion.rememberEntrance
import com.novelrealm.mobile.core.designsystem.notice.NrNoticeQueue
import com.novelrealm.mobile.core.designsystem.notice.NrSnackbarHost
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.surface.NrDarkSystemBars
import com.novelrealm.mobile.core.designsystem.theme.NovelRealmTheme
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance
import com.novelrealm.mobile.core.ui.navigation.MoveWhenResumed
import com.novelrealm.mobile.feature.quote.ambient.ForgeAmbient
import com.novelrealm.mobile.feature.quote.arrangement.ArrangeLane
import com.novelrealm.mobile.feature.quote.lanes.BackdropLane
import com.novelrealm.mobile.feature.quote.lanes.IdleCaption
import com.novelrealm.mobile.feature.quote.lanes.LetterLane
import com.novelrealm.mobile.feature.quote.lanes.ShareLane
import com.novelrealm.mobile.feature.quote.lanes.SignatureLane
import com.novelrealm.mobile.feature.quote.lanes.TemplateLane
import com.novelrealm.mobile.feature.quote.rewrite.RewriteBar
import com.novelrealm.mobile.feature.quote.sharing.CONFIRMED
import com.novelrealm.mobile.feature.quote.sharing.ForgeLaunchers
import com.novelrealm.mobile.feature.quote.sharing.REJECTED
import com.novelrealm.mobile.feature.quote.sharing.ShareHooks
import com.novelrealm.mobile.feature.quote.sharing.rememberForgeLaunchers
import com.novelrealm.mobile.feature.quote.stage.CardStage
import com.novelrealm.mobile.feature.quote.stage.StageContext

private const val ENTRY_SCALE = 0.08f

/**
 * La Forge: the card as large as the screen allows, the lane of the open tool under it and the dock of the five
 * tools. Always dark, so that the card is the brightest thing on the screen. Back closes the keyboard, then the
 * excerpt, then the open tool, then the forge.
 */
@Composable
internal fun ForgeScreen(
    navigation: ForgeNavigation,
    modifier: Modifier = Modifier,
    viewModel: ForgeViewModel = viewModel(factory = ForgeViewModel.Factory),
    appearance: NrAppearance = materialAppearance(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val leave = {
        viewModel.onAction(ForgeAction.Leave)
        navigation.onBack()
    }

    NrDarkSystemBars()
    BackHandler {
        when {
            state.rewriting -> viewModel.onAction(ForgeAction.Rewrite(false))
            state.trimming -> viewModel.onAction(ForgeAction.Excerpt(false))
            state.tool != null -> viewModel.onAction(ForgeAction.Tool(null))
            else -> leave()
        }
    }

    NovelRealmTheme(appearance.inTheDark()) {
        val savedNotice = stringResource(R.string.quote_forge_card_saved_message)
        val context = StageContext(state, this, viewModel::onAction)
        val launchers = rememberForgeLaunchers(state.launch, state.passage.chapter, viewModel::onAction)

        NoticeHaptics(state)
        Composing(state, navigation, viewModel::onAction)
        Closing(state, navigation, viewModel::onAction, savedNotice)
        Surface(modifier, color = colors.canvas, contentColor = colors.ink) {
            ForgeFrame(slots(context, launchers, navigation.copy(onBack = leave)), state.rewriting,
                context.appearance.motion)
        }
    }
}

@Composable
private fun slots(context: StageContext, launchers: ForgeLaunchers, navigation: ForgeNavigation): ForgeSlots {
    val state = context.state
    val onAction = context.onAction
    val entrance = rememberEntrance(arriving = true, context.appearance)
    val rise = with(LocalDensity.current) { NrSpace.xxl.toPx() }
    val dock = listOf(
        NrToolItem(stringResource(R.string.quote_forge_tool_template_label), Icons.Outlined.AutoAwesomeMosaic),
        NrToolItem(stringResource(R.string.quote_forge_tool_text_label), Icons.Outlined.TextFields),
        NrToolItem(stringResource(R.string.quote_forge_tool_background_label), Icons.Outlined.Wallpaper),
        NrToolItem(stringResource(R.string.quote_forge_tool_signature_label), Icons.Outlined.Badge),
        NrToolItem(stringResource(R.string.quote_forge_tool_layout_label), Icons.Outlined.OpenWith),
    )

    val entering = Modifier.graphicsLayer {
        alpha = entrance.value
        translationY = (1f - entrance.value) * rise
    }

    return ForgeSlots(
        ambient = {
            ForgeAmbient(state.swatches.photo ?: state.swatches.cover, context.appearance, state.rewriting, it)
        },
        topBar = { ForgeTopBar(state.topBar(), onAction, navigation.onBack, it) },
        stage = {
            CardStage(context, it.graphicsLayer {
                val scale = 1f - ENTRY_SCALE * (1f - entrance.value)
                scaleX = scale
                scaleY = scale
                alpha = entrance.value
            })
        },
        lane = { ForgeLane(context, launchers, navigation, it.then(entering)) },
        dock = {
            NrToolDock(dock, state.tool?.ordinal?.takeIf { index -> index < dock.size },
                { index -> onAction(ForgeAction.Tool(ForgeTool.entries[index])) }, it.then(entering))
        },
        rewrite = { RewriteBar(context, it) },
        notices = {
            NrSnackbarHost(NrNoticeQueue(state.notices) { id, result -> onAction(ForgeAction.Notice(id, result)) },
                it, context.appearance.motion)
        },
    )
}

@Composable
private fun ForgeLane(context: StageContext, launchers: ForgeLaunchers, navigation: ForgeNavigation,
    modifier: Modifier = Modifier) {
    NrToolLane(context.state.tool, modifier) { tool ->
        when (tool) {
            null -> IdleCaption(context)
            ForgeTool.MODELE -> TemplateLane(context)
            ForgeTool.TEXTE -> LetterLane(context)
            ForgeTool.FOND -> BackdropLane(context, launchers.pickPhoto)
            ForgeTool.SIGNATURE -> SignatureLane(context)
            ForgeTool.DISPOSITION -> ArrangeLane(context)
            ForgeTool.PARTAGE -> ShareLane(context, ShareHooks(launchers.save, navigation.onOpenPost,
                navigation.publisher(context.onAction)))
        }
    }
}

/** “Publish” saves the card on screen first; the forge opened from the composer has none. */
private fun ForgeNavigation.publisher(onAction: (ForgeAction) -> Unit): (() -> Unit)? =
    onCompose?.let { { onAction(ForgeAction.Publish) } }

/** Opens the composer on the kept quote's card, once the card on screen is saved. */
@Composable
private fun Composing(state: ForgeUiState, navigation: ForgeNavigation, onAction: (ForgeAction) -> Unit) {
    MoveWhenResumed(state.composing) {
        state.savedQuote?.let { navigation.onCompose?.invoke(it, state.passage) }
        onAction(ForgeAction.Consumed(ForgeEvent.COMPOSE))
    }
}

/** Closes the forge once “Save” saved the card, the screen under it saying so. */
@Composable
private fun Closing(state: ForgeUiState, navigation: ForgeNavigation, onAction: (ForgeAction) -> Unit,
    savedNotice: String) {
    MoveWhenResumed(state.closing) {
        onAction(ForgeAction.Consumed(ForgeEvent.CLOSE))
        onAction(ForgeAction.Leave)
        navigation.onSaved(savedNotice)
    }
}

/** A success buzzes once, a failure refuses, when their notice shows. */
@Composable
private fun NoticeHaptics(state: ForgeUiState) {
    val haptics = rememberNrHaptics()
    val latest = state.notices.lastOrNull()?.id

    SideEffect(latest) {
        when {
            latest == null -> Unit
            latest.startsWith(CONFIRMED) -> haptics.confirm()
            latest.startsWith(REJECTED) -> haptics.reject()
        }
    }
}

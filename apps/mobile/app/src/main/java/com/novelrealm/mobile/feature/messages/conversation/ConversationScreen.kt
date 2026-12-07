package com.novelrealm.mobile.feature.messages.conversation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novelrealm.mobile.core.designsystem.connectivity.networkAvailable
import com.novelrealm.mobile.core.designsystem.frame.NrFrame
import com.novelrealm.mobile.core.designsystem.frame.NrScreen
import com.novelrealm.mobile.core.designsystem.frame.NrTopBarSpec
import com.novelrealm.mobile.core.designsystem.notice.NrNoticeQueue
import com.novelrealm.mobile.core.ui.emoji.palette.ReactionPalette
import com.novelrealm.mobile.core.ui.gif.GifFavoriteHearts
import com.novelrealm.mobile.core.ui.navigation.MoveWhenResumed
import com.novelrealm.mobile.feature.messages.bubble.BubbleEvents
import com.novelrealm.mobile.feature.messages.chrome.messageFeedback
import com.novelrealm.mobile.feature.messages.draft.ComposerEvents
import com.novelrealm.mobile.feature.messages.draft.MessageComposer
import com.novelrealm.mobile.feature.messages.entry.ConversationRemoval
import com.novelrealm.mobile.feature.messages.entry.MessageSessionAction
import com.novelrealm.mobile.feature.messages.entry.MessageSessionViewModel
import com.novelrealm.mobile.feature.messages.entry.messageSession
import com.novelrealm.mobile.feature.messages.info.ConversationOverlay
import com.novelrealm.mobile.feature.messages.info.ConversationSheets
import com.novelrealm.mobile.feature.messages.info.rememberCopy
import com.novelrealm.mobile.feature.messages.info.rememberOverlayState
import com.novelrealm.mobile.feature.messages.reaction.ReactionPalettePanel
import com.novelrealm.mobile.feature.messages.requests.RequestFooter
import com.novelrealm.mobile.feature.messages.requests.RequestFooterEvents
import com.novelrealm.mobile.feature.messages.start.ClosedFooter
import com.novelrealm.mobile.feature.messages.start.ConversationStartCard
import com.novelrealm.mobile.feature.messages.start.OutgoingFooter
import com.novelrealm.mobile.feature.messages.start.RequestNotice
import com.novelrealm.mobile.feature.messages.start.StartCardSpec
import com.novelrealm.mobile.feature.messages.thread.MessageTimeline
import com.novelrealm.mobile.feature.messages.thread.TimelineSlots

@Composable
internal fun ConversationScreen(navigation: ConversationNavigation, modifier: Modifier = Modifier,
    viewModel: ConversationViewModel = viewModel(factory = ConversationViewModel.Factory),
    session: MessageSessionViewModel = messageSession()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val online = networkAvailable()

    LifecycleResumeEffect(viewModel) {
        viewModel.onAction(ConversationAction.Start)
        onPauseOrDispose { viewModel.onAction(ConversationAction.Stop) }
    }

    SideEffect(online) { if (online) viewModel.onAction(ConversationAction.Online) }
    MoveWhenResumed(state.exit != null) { state.exit?.let { leave(it, state, session, navigation.onBack) } }
    MoveWhenResumed(state.anchor != null) {
        state.anchor?.let {
            viewModel.onAction(ConversationAction.AnchorOpened)
            navigation.onChapter(it.novelId, it.chapterId, it.blockIndex)
        }
    }

    LifecycleResumeEffect(state.chat?.id) {
        state.chat?.id?.let(navigation.onRead)
        onPauseOrDispose {}
    }

    Box(modifier) {
        ReactionPalettePanel { palette -> ConversationContent(state, navigation, viewModel::onAction, palette) }
    }
}

/** Hands the list what the conversation leaves to it: a deletion or a refusal with its undo, or a note. */
private fun leave(exit: ConversationExit, state: ConversationUiState, session: MessageSessionViewModel,
    back: () -> Unit) {
    val id = state.chat?.id

    if (id != null && (exit.delete || exit.refuse)) {
        session.onAction(MessageSessionAction.Remove(ConversationRemoval(id, refuse = exit.refuse)))
    }

    exit.note?.let { session.onAction(MessageSessionAction.Note(it)) }
    back()
}

@Composable
private fun ConversationContent(state: ConversationUiState, nav: ConversationNavigation,
    send: (ConversationAction) -> Unit, palette: ReactionPalette) {
    val overlay = rememberOverlayState()
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val copy = rememberCopy(send)
    val hearts = GifFavoriteHearts(state.gifFavorites) { send(ConversationAction.ToggleGifFavorite(it)) }
    val events = BubbleEvents(send, nav, palette, { overlay.open(ConversationOverlay.Emoji(it.id)) },
        { overlay.open(ConversationOverlay.Reactors(it.id)) }, copy, hearts)
    val composer = ComposerEvents(send) { overlay.open(ConversationOverlay.Attach) }
    val acknowledge by rememberUpdatedState(send)

    LaunchedEffect(state.focusField, state.canWrite) {
        if (state.focusField && state.canWrite) {
            runCatching { focus.requestFocus() }
            keyboard?.show()
            acknowledge(ConversationAction.FieldFocused)
        }
    }

    Box(Modifier.fillMaxSize()) {
        ConversationFrame(state, events, ConversationBars(composer, focus, { overlay.open(ConversationOverlay.Info) },
            { overlay.open(ConversationOverlay.Block) }))

        if (overlay.current == ConversationOverlay.Gif) {
            BackHandler { overlay.close() }
            nav.gifPicker(this, true, { send(ConversationAction.Gif(it)); overlay.close() }, { overlay.close() })
        }
    }

    ConversationSheets(state, overlay, events)
}

/** What the frame lends its bars: the composer's events and focus, and the way to the info sheet. */
private data class ConversationBars(val composer: ComposerEvents, val focus: FocusRequester, val info: () -> Unit,
    val block: () -> Unit)

@Composable
private fun ConversationFrame(state: ConversationUiState, events: BubbleEvents, bars: ConversationBars) {
    val chat = state.chat
    val error = state.error?.takeUnless { chat != null }
    val feedback = messageFeedback(state.loading && chat == null, error, chat != null || state.refused) {
        events.send(ConversationAction.Refresh)
    }

    val notices = state.notices.map { it.notice } + state.removals.map { it.notice }
    val queue = NrNoticeQueue(notices) { id, result -> events.send(ConversationAction.ResolveNotice(id, result)) }
    val bar = if (chat == null) NrTopBarSpec(state.profile?.member?.pseudo ?: "Conversation", events.nav.onBack)
        else null
    val frame = NrFrame.Detail(bar, bottomBar = { BottomBar(state, events, bars) })

    NrScreen(frame, feedback.copy(notices = queue)) { pad ->
        Column(Modifier.fillMaxSize().padding(pad)) {
            if (chat != null) ConversationHeader(chat, state.typing, events.nav, bars.info)

            if (chat != null) MessageTimeline(state, events, TimelineSlots { StartCard(state, events) },
                Modifier.weight(1f))
        }
    }
}

@Composable
private fun StartCard(state: ConversationUiState, events: BubbleEvents) {
    val chat = state.chat ?: return

    ConversationStartCard(StartCardSpec(chat.member, state.profile, state.common),
        { events.nav.onMember(chat.member.id) })
}

@Composable
private fun BottomBar(state: ConversationUiState, events: BubbleEvents, bars: ConversationBars) {
    val peer = state.chat?.member?.pseudo ?: state.profile?.member?.pseudo ?: return

    when {
        state.incoming -> RequestFooter(peer, state.busy, RequestFooterEvents(
            { events.send(ConversationAction.Decide(it)) }, bars.block))
        state.outgoing -> OutgoingFooter(peer)
        state.closedToYou -> ClosedFooter(peer)
        state.canWrite -> Column {
            if (state.firstRequest) RequestNotice(peer)
            MessageComposer(state, bars.composer, bars.focus, events.palette)
        }
    }
}

package com.novelrealm.mobile.feature.messages.conversation

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.client.model.ConversationStatus
import com.novelrealm.client.model.DirectMemberResponse
import com.novelrealm.client.model.EventKind
import com.novelrealm.client.model.PreferencesRequest
import com.novelrealm.mobile.core.data.discussion.DiscussionComposerStore
import com.novelrealm.mobile.core.data.messages.ConversationRepository
import com.novelrealm.mobile.core.data.messages.MessageDirectoryRepository
import com.novelrealm.mobile.core.data.messages.MessageRepository
import com.novelrealm.mobile.core.data.messages.MessagingLiveRepository
import com.novelrealm.mobile.core.designsystem.notice.NrNoticeResult
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.dataOrNull
import com.novelrealm.mobile.core.ui.gif.GifFavoriteSet
import com.novelrealm.mobile.di.appContainer
import com.novelrealm.mobile.R
import com.novelrealm.mobile.feature.messages.chrome.wording
import com.novelrealm.mobile.feature.messages.draft.ConversationOutbox
import com.novelrealm.mobile.feature.messages.thread.ConversationAddress
import com.novelrealm.mobile.feature.messages.thread.ConversationCommands
import com.novelrealm.mobile.feature.messages.thread.ConversationHistory
import com.novelrealm.mobile.feature.messages.thread.ConversationSignals
import com.novelrealm.mobile.feature.messages.thread.ConversationUpdates
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal class ConversationViewModel(
    private val conversations: ConversationRepository,
    private val live: MessagingLiveRepository,
    messages: MessageRepository,
    private val directory: MessageDirectoryRepository,
    private val discussion: DiscussionComposerStore,
    saved: SavedStateHandle,
) : ViewModel() {
    private val state = MutableStateFlow(ConversationUiState())
    val uiState: StateFlow<ConversationUiState> = state.asStateFlow()
    private val updates = ConversationUpdates({ state.value }) { change -> state.update(change) }
    private val memberId: Long = saved["memberId"] ?: 0
    private val history = ConversationHistory(updates, conversations, messages,
        ConversationAddress(saved["conversationId"] ?: 0, memberId))
    private val signals = ConversationSignals(updates, conversations, viewModelScope)
    private val outbox = ConversationOutbox(updates, messages, saved, viewModelScope)
    private val commands = ConversationCommands(updates, messages, directory, viewModelScope)
    private var stream: Job? = null
    private var peerLoaded = 0L

    init {
        viewModelScope.launch {
            directory.me().dataOrNull()?.let { me ->
                state.update { it.copy(author = DirectMemberResponse(me.avatarUrl, me.id, me.pseudo)) }
            }

            val available = discussion.gifsAvailable()
            state.update { it.copy(gifAvailable = available) }
        }

        viewModelScope.launch {
            discussion.gifFavorites().collect { favorites ->
                state.update { it.copy(gifFavorites = GifFavoriteSet(favorites)) }
            }
        }
    }

    fun onAction(action: ConversationAction) {
        when (action) {
            ConversationAction.Start -> start()
            ConversationAction.Stop -> stop()
            ConversationAction.Refresh -> viewModelScope.launch { refresh() }
            ConversationAction.Older -> viewModelScope.launch { history.older() }
            ConversationAction.Online -> viewModelScope.launch { outbox.online(); refresh() }
            is ConversationAction.Read -> viewModelScope.launch { signals.read(action.id) }
            is ConversationAction.Decide -> decide(action.accept)
            is ConversationAction.JumpToReply -> viewModelScope.launch { history.reach(action.id) }
            is ConversationAction.ResolveNotice -> resolveNotice(action)
            is ConversationAction.ToggleGifFavorite ->
                discussion.toggleGifFavorite(action.gif) { refusal -> notify(refusal.wording()) }
            ConversationAction.AnchorOpened, ConversationAction.FieldFocused, ConversationAction.Jumped,
            ConversationAction.DeleteConversation, is ConversationAction.RevealTime ->
                state.update { it.settled(action) }
            else -> interact(action)
        }
    }

    private fun interact(action: ConversationAction) {
        when (action) {
            ConversationAction.Send -> viewModelScope.launch { signals.stopTyping(); outbox.send(); refresh() }
            is ConversationAction.Retry -> viewModelScope.launch { outbox.retry(action.clientId); refresh() }
            is ConversationAction.Text -> { outbox.compose(action); signals.typed() }
            is ConversationAction.Edit, is ConversationAction.Reply,
            is ConversationAction.Gif, is ConversationAction.Share,
            is ConversationAction.Mention, ConversationAction.CancelContext -> outbox.compose(action)
            is ConversationAction.Mute -> preferences(PreferencesRequest(muted = action.value))
            is ConversationAction.Pin -> preferences(PreferencesRequest(pinned = action.value))
            is ConversationAction.Archive -> archive(action.value)
            ConversationAction.ClearAttachment -> outbox.clearAttachment()
            else -> viewModelScope.launch {
                commands.run(action)

                if (action is ConversationAction.React) refresh()
            }
        }
    }

    /** A plain snackbar ends here, its « Annuler » replaying its undo; a removal's goes to the commands. */
    private fun resolveNotice(action: ConversationAction.ResolveNotice) {
        val notice = state.value.notices.firstOrNull { it.id == action.id }

        if (notice == null) {
            viewModelScope.launch { commands.run(action) }

            return
        }

        state.update { it.copy(notices = it.notices - notice) }

        if (action.result == NrNoticeResult.Performed) notice.undo?.let(::onAction)
    }

    private fun start() {
        signals.resume()
        stream?.cancel()
        stream = viewModelScope.launch {
            history.cached()
            launch { refresh() }
            live.events.collect { event ->
                if (event.conversationId == null || event.conversationId == state.value.chat?.id) {
                    if (event.kind == EventKind.TYPING) signals.received(event) else refresh()
                }
            }
        }
    }

    private fun stop() {
        stream?.cancel()
        signals.pause()
        commands.commitAll()
    }

    private suspend fun refresh() {
        history.refresh()
        outbox.reconcile()
        loadPeer()
    }

    /** The profile and the novels in common of the start card, and whether a first message gets through. */
    private suspend fun loadPeer() {
        val current = state.value
        val peer = current.chat?.member?.id ?: memberId.takeIf { current.refused } ?: return

        if (peer == peerLoaded) return

        peerLoaded = peer

        val profile = directory.profile(peer).dataOrNull()
        state.update { it.copy(profile = profile) }

        val candidate = directory.candidate(peer).dataOrNull()
        val draft = current.chat == null || current.chat.status == ConversationStatus.DRAFT

        state.update {
            it.copy(reach = candidate?.reach, common = candidate?.commonNovels,
                focusField = if (draft) it.chat?.status == ConversationStatus.DRAFT else it.focusField)
        }
    }

    private fun decide(accept: Boolean) {
        val id = state.value.chat?.id ?: return

        if (!accept) state.update { it.copy(exit = ConversationExit(refuse = true)) }

        if (!accept || state.value.busy) return

        state.update { it.copy(busy = true) }
        viewModelScope.launch {
            when (val result = conversations.decide(id, true)) {
                is ApiResult.Success -> {
                    refresh()
                    state.update { it.copy(focusField = true) }
                }
                is ApiResult.Error -> notify(result.wording())
            }

            state.update { it.copy(busy = false) }
        }
    }

    private fun preferences(change: PreferencesRequest, done: () -> Unit = {}) {
        val id = state.value.chat?.id ?: return

        viewModelScope.launch {
            when (val result = conversations.update(id, change)) {
                is ApiResult.Success -> {
                    state.update { it.copy(chat = result.data) }
                    done()
                }
                is ApiResult.Error -> notify(result.wording())
            }
        }
    }

    private fun archive(value: Boolean) = preferences(PreferencesRequest(archived = value)) {
        val message = if (value) R.string.messages_conversation_archive_message
        else R.string.messages_conversation_unarchive_message
        state.update { it.copy(notices = it.notices + ConversationNotice(UiText.Resource(message),
            ConversationAction.Archive(!value))) }
    }

    private fun notify(message: UiText) = state.update { it.copy(notices = it.notices + ConversationNotice(message)) }

    companion object {
        val Factory = viewModelFactory { initializer {
            val c = appContainer()
            val discussion = DiscussionComposerStore(c.userRepository, c.gifRepository, c.appScope,
                c.gifFavoritesRepository)

            ConversationViewModel(c.conversationRepository, c.messagingLiveRepository, c.messageRepository,
                c.messageDirectoryRepository, discussion, createSavedStateHandle()).also { it.addCloseable(discussion) }
        } }
    }
}

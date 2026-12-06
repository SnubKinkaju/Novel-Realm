package com.novelrealm.mobile.feature.member.lists

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.client.model.MemberRelationStatus
import com.novelrealm.mobile.core.data.account.MemberCommand
import com.novelrealm.mobile.core.data.account.MemberListTab
import com.novelrealm.mobile.core.data.account.RelationshipRepository
import com.novelrealm.mobile.core.data.account.followCommand
import com.novelrealm.mobile.core.data.account.memberMessage
import com.novelrealm.mobile.core.data.readersearch.SuggestionDeck
import com.novelrealm.mobile.core.data.readersearch.SuggestionSource
import com.novelrealm.mobile.core.data.session.SessionStore
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.di.appContainer
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.net.HttpURLConnection.HTTP_FORBIDDEN
import java.net.HttpURLConnection.HTTP_NOT_FOUND

private const val FILTER_DELAY = 250L
private const val SUGGESTIONS = 8

/** Whose list a page shows; the key of its ViewModel, one per member and tab. */
internal data class MemberListPage(val memberId: Long, val tab: MemberListTab, val owner: Boolean) {
    val key: String get() = "member-list-$memberId-$tab"

    fun handle() = SavedStateHandle(mapOf(MEMBER to memberId, TAB to tab.name, OWNER to owner))

    companion object {
        const val MEMBER = "memberId"
        const val TAB = "tab"
        const val OWNER = "owner"
    }
}

/**
 * One tab of the member lists, read page by page. A follow flips the row's pill and keeps the row; removing a
 * follower or refusing a request takes the row away at once and reaches the server only when the notice ends without
 * « Annuler », even once the page is gone.
 */
class MemberListViewModel(handle: SavedStateHandle, private val relationships: RelationshipRepository,
    session: SessionStore) : ViewModel() {
    private val memberId: Long = handle[MemberListPage.MEMBER] ?: 0L
    private val tab = MemberListTab.valueOf(handle[MemberListPage.TAB] ?: MemberListTab.Followers.name)
    private val owner: Boolean = handle[MemberListPage.OWNER] ?: false
    private val state = MutableStateFlow(MemberListUiState(ownerPseudo = session.pseudo.value))
    private val deck = if (owner && tab == MemberListTab.Following) {
        SuggestionDeck(SuggestionSource(SUGGESTIONS), relationships, viewModelScope)
    } else {
        null
    }

    val uiState: StateFlow<MemberListUiState> = combine(state, deck?.uiState ?: flowOf(null)) { list, suggested ->
        list.copy(suggestions = suggested)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, state.value)

    private var read: Job? = null

    init {
        load(first = true, debounce = false)

        if (tab == MemberListTab.Received || tab == MemberListTab.Sent) summary()
        viewModelScope.launch {
            relationships.relationChanges.collect { state.update { s -> s.withRelation(it.memberId, it.relation) } }
        }
    }

    fun onAction(action: MemberListAction) {
        when (action) {
            MemberListAction.Refresh -> {
                state.update { it.copy(refreshing = true) }
                load(first = true, debounce = false)
            }
            MemberListAction.Retry -> load(first = state.value.page.rows.isEmpty(), debounce = false)
            MemberListAction.More -> if (!state.value.page.loading) load(first = false, debounce = false)
            MemberListAction.RefreshSummary -> summary()
            is MemberListAction.Filter -> filter(action.query)
            is MemberListAction.Follow -> follow(action.memberId)
            is MemberListAction.Answer -> answer(action.memberId, action.accept)
            is MemberListAction.RemoveFollower -> state.update {
                it.deferring(action.memberId, MemberCommand.RemoveFollower, null)
            }
            is MemberListAction.Mute -> mute(action.memberId)
            is MemberListAction.NoticeHandled -> resolve(action)
            else -> deck?.handle(action)
        }
    }

    private fun answer(id: Long, accept: Boolean) {
        if (accept) accept(id) else state.update { it.deferring(id, MemberCommand.Refuse, "Demande refusée") }
    }

    private fun filter(query: String) {
        if (query == state.value.query) return
        state.update { it.copy(query = query) }
        load(first = true, debounce = true)
    }

    private fun load(first: Boolean, debounce: Boolean) {
        val cursor = if (first) null else state.value.page.cursor ?: return
        val query = state.value.query.trim()
        read?.cancel()
        state.update { it.copy(page = it.page.started(first)) }

        read = viewModelScope.launch {
            if (debounce) delay(FILTER_DELAY)

            val result = relationships.readers(tab, memberId, query, cursor)
            state.update { current ->
                when (result) {
                    is ApiResult.Success -> current.copy(refreshing = false, page = current.page.arrived(
                        result.data.items, result.data.nextCursor, first) { it.id })
                    is ApiResult.Error -> current.copy(refreshing = false, page = current.page.failed(result, first),
                        privateList = result.code == HTTP_FORBIDDEN || result.code == HTTP_NOT_FOUND)
                }
            }
        }
    }

    private fun summary() {
        viewModelScope.launch {
            val result = relationships.requestSummary()

            if (result is ApiResult.Success) state.update { it.copy(summary = result.data) }
        }
    }

    private fun follow(id: Long) {
        val command = state.value.page.rows.firstOrNull { it.id == id }?.relation?.followCommand() ?: return

        run(id, command) { relation -> state.update { it.withRelation(id, relation ?: MemberRelationStatus.NONE) } }
    }

    private fun accept(id: Long) {
        val row = state.value.page.rows.firstOrNull { it.id == id } ?: return

        run(id, MemberCommand.Accept) {
            state.update { current ->
                val notice = ListNotice("${row.pseudo} vous suit désormais")
                current.withRows(current.page.rows - row).copy(notices = current.notices + notice).answered()
            }

            summary()
        }
    }

    private fun mute(id: Long) {
        val rows = state.value.page.rows
        val index = rows.indexOfFirst { it.id == id }

        if (index < 0) return
        run(id, MemberCommand.Mute) {
            state.update { current ->
                val undo = ListUndo.Muted(rows[index], index)
                val notice = ListNotice("Lecteur en sourdine", undo)
                current.withRows(current.page.rows - rows[index]).copy(notices = current.notices + notice)
            }
        }
    }

    private fun run(id: Long, command: MemberCommand, done: (MemberRelationStatus?) -> Unit) {
        if (id in state.value.busy) return
        state.update { it.copy(busy = it.busy + id) }

        viewModelScope.launch {
            val result = relationships.change(id, command)
            state.update { it.copy(busy = it.busy - id) }

            when (result) {
                is ApiResult.Success -> done(result.data)
                is ApiResult.Error -> state.update {
                    it.copy(notices = it.notices + ListNotice(result.memberMessage()))
                }
            }
        }
    }

    private fun resolve(action: MemberListAction.NoticeHandled) {
        val notice = state.value.notices.firstOrNull { it.id == action.id } ?: return
        state.update { it.copy(notices = it.notices - notice) }

        val undo = notice.undo

        when {
            undo is ListUndo.Deferred && action.undo -> state.update { it.restored(undo) }
            undo is ListUndo.Deferred -> {
                if (undo.command == MemberCommand.Refuse) state.update { it.answered() }

                val sent = relationships.changeDetached(undo.row.id, undo.command)
                viewModelScope.launch {
                    sent.join()
                    summary()
                }
            }
            undo is ListUndo.Muted && action.undo -> viewModelScope.launch {
                if (relationships.change(undo.row.id, MemberCommand.Unmute) is ApiResult.Success) {
                    state.update { it.restored(undo) }
                }
            }
        }
    }

    /** A removal still waiting for its notice to end is sent anyway: leaving the page does not undo it. */
    override fun onCleared() {
        state.value.notices.mapNotNull { it.undo as? ListUndo.Deferred }.forEach { pending ->
            relationships.changeDetached(pending.row.id, pending.command)
        }
    }

    companion object {
        internal fun factory(page: MemberListPage) = viewModelFactory {
            initializer {
                val container = appContainer()
                MemberListViewModel(page.handle(), container.relationshipRepository, container.sessionStore)
            }
        }
    }
}

private fun SuggestionDeck.handle(action: MemberListAction) {
    when (action) {
        is MemberListAction.FollowSuggestion -> follow(action.memberId)
        is MemberListAction.DismissSuggestion -> dismiss(action.memberId)
        is MemberListAction.SuggestionNoticeHandled -> resolve(action.id, action.undo)
        else -> Unit
    }
}

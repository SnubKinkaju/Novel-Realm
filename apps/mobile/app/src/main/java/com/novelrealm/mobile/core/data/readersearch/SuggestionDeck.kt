package com.novelrealm.mobile.core.data.readersearch

import com.novelrealm.client.model.MemberRelationStatus
import com.novelrealm.client.model.MemberSuggestionResponse
import com.novelrealm.mobile.core.data.account.followCommand
import com.novelrealm.mobile.core.data.account.RelationshipRepository
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.ui.noticequeue.MemberFeedback
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Readers suggested to the viewer, or close to a profile. [loaded] says the list arrived, even empty; [failed] that it
 * could not; [touched] holds the suggestions followed or dismissed, so a carousel all acted upon folds away.
 */
data class SuggestedReaders(
    val rows: List<MemberSuggestionResponse> = emptyList(),
    val loaded: Boolean = false,
    val failed: Boolean = false,
    val busy: Set<Long> = emptySet(),
    val touched: Set<Long> = emptySet(),
    val notices: List<SuggestionNotice> = emptyList(),
)

/** [row] and [index] put back a dismissed suggestion. */
data class SuggestionNotice(val message: MemberFeedback, val row: MemberSuggestionResponse? = null, val index: Int = 0,
    val id: String = UUID.randomUUID().toString())

/** Whose suggestions: the viewer's own when [profileId] is null, else the readers close to that profile. */
data class SuggestionSource(val limit: Int, val profileId: Long? = null)

/**
 * A short list of suggested readers that a panel or a carousel shows, whatever screen holds it: its owner's
 * ViewModel gives it its scope. Following flips the pill in place; dismissing hides the reader at once, on the server
 * too, until « Annuler » brings them back where they were.
 */
class SuggestionDeck(private val source: SuggestionSource, private val relationships: RelationshipRepository,
    private val scope: CoroutineScope) {
    private val state = MutableStateFlow(SuggestedReaders())
    val uiState: StateFlow<SuggestedReaders> = state.asStateFlow()

    init {
        scope.launch { load() }
        scope.launch { relationships.relationChanges.collect { relate(it.memberId, it.relation) } }
        scope.launch { relationships.unsuggested.collect(::forget) }
    }

    /** Follows, unfollows or cancels the request, from the relation the suggestion shows. */
    fun follow(id: Long) {
        val command = state.value.rows.firstOrNull { it.member.id == id }?.member?.relation?.followCommand() ?: return

        if (id in state.value.busy) return
        state.update { it.copy(busy = it.busy + id) }

        scope.launch {
            val result = relationships.change(id, command)
            state.update { it.copy(busy = it.busy - id) }

            when (result) {
                is ApiResult.Success -> {
                    relate(id, result.data ?: MemberRelationStatus.NONE)
                    state.update { it.copy(touched = it.touched + id) }
                }
                is ApiResult.Error -> state.update {
                    it.copy(notices = it.notices + SuggestionNotice(MemberFeedback.Failure(result)))
                }
            }
        }
    }

    fun dismiss(id: Long) {
        val rows = state.value.rows
        val index = rows.indexOfFirst { it.member.id == id }

        if (index < 0) return

        val notice = SuggestionNotice(MemberFeedback.SuggestionHidden, rows[index], index)
        state.update { it.copy(rows = rows - rows[index], touched = it.touched + id, notices = it.notices + notice) }
        scope.launch { relationships.dismiss(id) }
    }

    fun resolve(noticeId: String, undo: Boolean) {
        val notice = state.value.notices.firstOrNull { it.id == noticeId } ?: return
        state.update { it.copy(notices = it.notices - notice) }

        val row = notice.row

        if (!undo || row == null) return
        state.update {
            val rows = it.rows.toMutableList().apply { add(notice.index.coerceAtMost(size), row) }
            it.copy(rows = rows, touched = it.touched - row.member.id)
        }

        scope.launch { relationships.restore(row.member.id) }
    }

    private suspend fun load() {
        val profile = source.profileId
        val result = if (profile == null) {
            when (val page = relationships.suggestions(null)) {
                is ApiResult.Success -> ApiResult.Success(page.data.items)
                is ApiResult.Error -> page
            }
        } else {
            relationships.similar(profile)
        }

        state.update {
            when (result) {
                is ApiResult.Success -> it.copy(rows = result.data.take(source.limit), loaded = true)
                is ApiResult.Error -> it.copy(loaded = true, failed = true)
            }
        }
    }

    /** A reader dismissed, muted or blocked elsewhere leaves without a notice: the screen that did it gave one. */
    private fun forget(id: Long) = state.update { current ->
        current.copy(rows = current.rows.filterNot { it.member.id == id })
    }

    private fun relate(id: Long, relation: MemberRelationStatus) = state.update { current ->
        current.copy(rows = current.rows.map {
            if (it.member.id == id) it.copy(member = it.member.copy(relation = relation)) else it
        })
    }
}

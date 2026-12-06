package com.novelrealm.mobile.feature.member.lists

import com.novelrealm.client.model.FollowRequestSummaryResponse
import com.novelrealm.client.model.MemberRelationStatus
import com.novelrealm.client.model.MemberSummaryResponse
import com.novelrealm.mobile.core.data.account.MemberCommand
import com.novelrealm.mobile.core.data.readersearch.SuggestedReaders
import com.novelrealm.mobile.feature.member.rows.PeoplePage
import java.util.UUID

/**
 * One tab of the member lists. [privateList] says the member's lists are closed to the viewer; [summary] is the
 * requests row of the owner's « Abonnés »; [ownerPseudo] names the signed-in member when a route has no pseudo;
 * [suggestions] fill the owner's « Abonnements » when it is empty or short.
 */
data class MemberListUiState(
    val page: PeoplePage<MemberSummaryResponse> = PeoplePage(),
    val query: String = "",
    val refreshing: Boolean = false,
    val privateList: Boolean = false,
    val busy: Set<Long> = emptySet(),
    val notices: List<ListNotice> = emptyList(),
    val summary: FollowRequestSummaryResponse? = null,
    val ownerPseudo: String? = null,
    val suggestions: SuggestedReaders? = null,
)

/**
 * [Deferred] is an act the member cannot undo alone, removing a follower or refusing a request: the row leaves at
 * once and [command] goes to the server only once the notice ends without « Annuler ». [Muted] was sent already.
 */
sealed interface ListUndo {
    val row: MemberSummaryResponse
    val index: Int

    data class Deferred(override val row: MemberSummaryResponse, override val index: Int,
        val command: MemberCommand) : ListUndo

    data class Muted(override val row: MemberSummaryResponse, override val index: Int) : ListUndo
}

data class ListNotice(val message: String, val undo: ListUndo? = null, val id: String = UUID.randomUUID().toString())

/** The requests received the tab row counts: a refusal waiting for its notice to end has already left the list. */
internal val MemberListUiState.receivedCount: Long
    get() {
        val refusing = notices.count { (it.undo as? ListUndo.Deferred)?.command == MemberCommand.Refuse }

        return (summary?.received ?: 0L) - refusing
    }

/** One request fewer, received, as soon as it is answered, before the server's count confirms it. */
internal fun MemberListUiState.answered() =
    copy(summary = summary?.let { it.copy(received = (it.received - 1).coerceAtLeast(0)) })

internal fun MemberListUiState.withRows(rows: List<MemberSummaryResponse>) = copy(page = page.copy(rows = rows))

internal fun MemberListUiState.withRelation(id: Long, relation: MemberRelationStatus) =
    withRows(page.rows.map { if (it.id == id) it.copy(relation = relation) else it })

internal fun MemberListUiState.restored(undo: ListUndo) =
    withRows(page.rows.toMutableList().apply { add(undo.index.coerceAtMost(size), undo.row) })

/** The row taken away at once, with the notice whose end sends [command] and whose « Annuler » brings it back. */
internal fun MemberListUiState.deferring(id: Long, command: MemberCommand, message: String?): MemberListUiState {
    val index = page.rows.indexOfFirst { it.id == id }
    val row = page.rows.getOrNull(index) ?: return this
    val notice = ListNotice(message ?: "${row.pseudo} retiré de vos abonnés", ListUndo.Deferred(row, index, command))

    return withRows(page.rows - row).copy(notices = notices + notice)
}

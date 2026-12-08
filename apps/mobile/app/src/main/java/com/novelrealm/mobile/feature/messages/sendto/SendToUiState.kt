package com.novelrealm.mobile.feature.messages.sendto

import com.novelrealm.client.model.MessageKind
import com.novelrealm.client.model.MessageShareResponse
import com.novelrealm.client.model.MessagingCandidateResponse
import com.novelrealm.client.model.MessagingReach
import com.novelrealm.mobile.core.ui.sendto.SendItem
import com.novelrealm.mobile.feature.messages.draft.MessageDraft
import java.util.UUID

/** The message the item makes, as the server will keep it. */
internal fun SendItem.draft(): MessageDraft = when (this) {
    is SendItem.Share -> MessageDraft(kind = card.kind(), share = card)
    is SendItem.Post -> MessageDraft(kind = MessageKind.POST, post = post)
}

/** A person the item may go to; [reach] stays null until the server said what a first message would meet. */
internal data class Recipient(val id: Long, val pseudo: String, val avatarUrl: String?,
    val conversationId: Long? = null, val reach: MessagingReach? = null) {
    val enabled get() = reach != MessagingReach.CLOSED
    val request get() = reach == MessagingReach.REQUEST
}

internal fun MessagingCandidateResponse.recipient() = Recipient(member.id, member.pseudo, member.avatarUrl,
    conversationId, reach)

/**
 * Where the sending to one person stands. Its client ids stay through every retry, so the server keeps a message
 * once however often it is sent again; the text gets a new one when the note changes before it went.
 */
internal data class Delivery(
    val shareKey: UUID = UUID.randomUUID(),
    val textKey: UUID = UUID.randomUUID(),
    val conversationId: Long? = null,
    val shareSent: Boolean = false,
    val textSent: Boolean = false,
    val error: String? = null,
) {
    fun done(withText: Boolean) = shareSent && (textSent || !withText)
}

/** What the snackbar says once everything went: « Envoyé », or « Envoyé à 3 personnes ». */
internal data class SendReceipt(val count: Int, val conversationId: Long?, val id: String = UUID.randomUUID()
    .toString()) {
    val message get() = if (count > 1) "Envoyé à $count personnes" else "Envoyé"
}

internal data class SendToUiState(
    val item: SendItem? = null,
    val query: String = "",
    val recents: List<Recipient> = emptyList(),
    val people: List<Recipient> = emptyList(),
    val next: String? = null,
    val loading: Boolean = true,
    val error: String? = null,
    val picked: List<Recipient> = emptyList(),
    val note: String = "",
    val deliveries: Map<Long, Delivery> = emptyMap(),
    val sending: Boolean = false,
    val receipt: SendReceipt? = null,
) {
    val pickedIds: Set<Long> get() = picked.mapTo(mutableSetOf()) { it.id }

    /** The people who did not get everything at the last try. */
    val failed: List<Recipient> get() = picked.filter { deliveries[it.id]?.error != null }

    val canLoadMore: Boolean get() = !loading && next != null

    val canSend: Boolean get() = !sending && picked.isNotEmpty()

    /** Whether [person] gets the note as a second message: a request holds only the item. */
    fun withText(person: Recipient): Boolean = note.isNotBlank() && !person.request

    /** A person who got everything already is shown as sent and is not sent it again. */
    fun sent(person: Recipient): Boolean = deliveries[person.id]?.done(withText(person)) ?: false
}

internal sealed interface SendToAction {
    /** The sheet opens on [item] with a new pick, unless it is still sending that same item. */
    data class Open(val item: SendItem) : SendToAction
    data class Search(val query: String) : SendToAction
    data object More : SendToAction
    data object Retry : SendToAction
    data class Toggle(val person: Recipient) : SendToAction
    data class Note(val text: String) : SendToAction
    data object Send : SendToAction

    /** The snackbar of [SendToUiState.receipt] went away. */
    data object Acknowledge : SendToAction
}

/**
 * Before typing, the recent conversations then the people followed; while typing, the results. The people picked
 * elsewhere stay in sight at the start, so a search never hides a check.
 */
internal fun SendToUiState.rows(): List<Recipient> {
    val listed = (if (query.isBlank()) recents + people else people).distinctBy { it.id }
    val shown = listed.mapTo(mutableSetOf()) { it.id }

    return picked.filterNot { it.id in shown } + listed
}

internal fun SendToUiState.buttonLabel(): String = when {
    sending -> "Envoi…"
    failed.isNotEmpty() -> "Réessayer"
    picked.size > 1 -> "Envoyer à ${picked.size} personnes"
    else -> "Envoyer"
}

/** The reach line of New message, for the people picked whose message will wait in their requests. */
internal fun SendToUiState.reachLine(): String? {
    val requests = picked.filter { it.request && !sent(it) }

    return when {
        requests.isEmpty() -> null
        picked.size == 1 -> "Votre message arrivera dans ses demandes"
        else -> "Arrivera dans les demandes de ${names(requests)}"
    }
}

/** A request holds a single message: the people it goes to get the item without the note. */
internal fun SendToUiState.noteLine(): String? =
    if (note.isNotBlank() && picked.any { it.request && !sent(it) }) {
        "Une demande tient en un message : votre texte n'y sera pas joint."
    } else null

internal fun SendToUiState.failureLine(): String? {
    val failed = failed.takeIf { it.isNotEmpty() } ?: return null
    val reason = deliveries[failed.first().id]?.error

    return "Non envoyé à ${names(failed)}" + reason?.let { " · $it" }.orEmpty()
}

private const val NAMED = 2

private fun names(people: List<Recipient>): String = when {
    people.size == 1 -> people.single().pseudo
    people.size == NAMED -> "${people[0].pseudo} et ${people[1].pseudo}"
    else -> "${people[0].pseudo}, ${people[1].pseudo} et ${people.size - NAMED} autres"
}

/** The kind of message the card makes: a quote, a chapter, else the novel. */
private fun MessageShareResponse.kind(): MessageKind = when {
    quoteId != null -> MessageKind.QUOTE
    chapterId != null -> MessageKind.CHAPTER
    else -> MessageKind.NOVEL
}

package com.novelrealm.mobile.core.ui.noticequeue

import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.notice.NrNotice
import com.novelrealm.mobile.core.designsystem.text.UiText
import java.util.UUID
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** A removal the screen already hides by [key], waiting for its [notice] and its « Annuler » to end. */
data class PendingCommit<K>(val key: K, val notice: NrNotice)

internal fun <K> List<PendingCommit<K>>.keys(): Set<K> = mapTo(mutableSetOf()) { it.key }

internal fun <K> List<PendingCommit<K>>.notices(): List<NrNotice> = map { it.notice }

/**
 * Removals shown at once and sent once their notice ends without « Annuler ». What still waits when [scope] ends is
 * sent then, so that leaving a screen never takes a removal back; [commitAll] sends it earlier, for a screen that
 * outlives the pages it serves. [changed] receives what waits, in the order it was staged.
 */
class DeferredCommits<K>(private val scope: CoroutineScope, private val changed: (List<PendingCommit<K>>) -> Unit) {
    private class Entry<K>(val pending: PendingCommit<K>) {
        val undo = CompletableDeferred<Boolean>()
    }

    private val entries = mutableListOf<Entry<K>>()

    /** Hides [key] under [message] until its notice ends; a key already waiting stays as it is, sent once. */
    fun stage(key: K, message: String, commit: suspend () -> Unit) = stage(key, UiText.Raw(message), commit)

    fun stage(key: K, message: UiText, commit: suspend () -> Unit) {
        if (entries.any { it.pending.key == key }) return

        val entry = Entry(
            PendingCommit(key, NrNotice(UUID.randomUUID().toString(), message, UiText.Resource(R.string.common_undo))))
        entries += entry
        publish()
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            var undone = false

            try {
                undone = entry.undo.await()
            } finally {
                withContext(NonCancellable) {
                    if (!undone) commit()

                    if (entries.remove(entry)) publish()
                }
            }
        }
    }

    /** The notice [noticeId] ended, with « Annuler » when [undo]; false when no removal waits on that notice. */
    fun resolve(noticeId: String, undo: Boolean): Boolean {
        val entry = entries.firstOrNull { it.pending.notice.id == noticeId } ?: return false

        if (undo && entries.remove(entry)) publish()

        entry.undo.complete(undo)

        return true
    }

    fun commitAll() {
        entries.toList().forEach { it.undo.complete(false) }
    }

    private fun publish() = changed(entries.map { it.pending })
}

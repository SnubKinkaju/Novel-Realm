package com.novelrealm.mobile.core.ui.discussion

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.novelrealm.mobile.core.designsystem.notice.NrNotice
import com.novelrealm.mobile.core.designsystem.notice.NrNoticeQueue
import com.novelrealm.mobile.core.designsystem.notice.NrNoticeResult
import com.novelrealm.mobile.core.designsystem.notice.NrSnackbarHost
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Leaving the reader ends the undo window and commits pending removals. */
internal class CommentRemovals(private val scope: CoroutineScope, private val changed: (Set<Long>) -> Unit) {
    private val decisions = linkedMapOf<Long, CompletableDeferred<Boolean>>()

    fun stage(id: Long, commit: suspend () -> Unit) {
        if (id in decisions) return

        val undo = CompletableDeferred<Boolean>()
        decisions[id] = undo
        changed(decisions.keys.toSet())
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            var cancelled = false

            try {
                cancelled = undo.await()
            } finally {
                withContext(NonCancellable) {
                    if (!cancelled) commit()
                    decisions.remove(id)
                    changed(decisions.keys.toSet())
                }
            }
        }
    }

    fun finish(id: Long, undo: Boolean) {
        decisions[id]?.complete(undo)
    }

    fun commitAll() {
        decisions.values.toList().forEach { it.complete(false) }
    }
}

@Composable
internal fun RemovalNotice(ids: Set<Long>, onFinish: (Long, Boolean) -> Unit, modifier: Modifier = Modifier) {
    val entries = ids.map { NrNotice(it.toString(), "Commentaire supprimé", "Annuler") }
    NrSnackbarHost(NrNoticeQueue(entries) { id, result ->
        onFinish(id.toLong(), result == NrNoticeResult.Performed)
    }, modifier)
}

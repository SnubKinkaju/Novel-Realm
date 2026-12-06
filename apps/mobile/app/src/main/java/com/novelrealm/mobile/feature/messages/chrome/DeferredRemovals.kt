package com.novelrealm.mobile.feature.messages.chrome

import com.novelrealm.mobile.core.designsystem.notice.NrNotice
import com.novelrealm.mobile.core.designsystem.notice.NrNoticeResult
import java.util.UUID

/** A removal shown at once and sent once its snackbar ends, unless « Annuler » takes it back. */
internal data class DeferredRemoval<T>(val target: T, val message: String,
    val id: String = UUID.randomUUID().toString()) {
    val notice = NrNotice(id, message, "Annuler")
}

/** What a snackbar's end means for its removal: [commit] is sent now, [restored] comes back on screen. */
internal data class RemovalOutcome<T>(val pending: List<DeferredRemoval<T>>, val commit: T? = null,
    val restored: T? = null)

/** Adds a removal; a second one on the same target replaces the first, which is committed. */
internal fun <T> List<DeferredRemoval<T>>.defer(removal: DeferredRemoval<T>): RemovalOutcome<T> {
    val previous = firstOrNull { it.target == removal.target }

    return RemovalOutcome(filterNot { it.target == removal.target } + removal, previous?.target)
}

internal fun <T> List<DeferredRemoval<T>>.resolve(id: String, result: NrNoticeResult): RemovalOutcome<T> {
    val removal = firstOrNull { it.id == id } ?: return RemovalOutcome(this)
    val rest = this - removal

    return if (result == NrNoticeResult.Performed) RemovalOutcome(rest, restored = removal.target)
    else RemovalOutcome(rest, commit = removal.target)
}

internal fun <T> List<DeferredRemoval<T>>.targets(): Set<T> = mapTo(mutableSetOf()) { it.target }

package com.novelrealm.mobile.feature.quote.drafting

import com.novelrealm.mobile.core.data.quotecard.QuoteCard

private const val DEPTH = 50

/**
 * The undo and redo stacks of a session. A continuous gesture pushes once, at its end; the pushes of one [coalesce]
 * group, the keystrokes of one keyboard session, make one step until [seal] closes the group.
 */
internal class CardHistory {
    private val undo = ArrayDeque<QuoteCard>()
    private val redo = ArrayDeque<QuoteCard>()
    private var group: String? = null

    val canUndo: Boolean get() = undo.isNotEmpty()
    val canRedo: Boolean get() = redo.isNotEmpty()

    /** Records [previous], the card before a change; a new change clears the redo stack. */
    fun push(previous: QuoteCard, coalesce: String? = null) {
        redo.clear()

        if (coalesce != null && coalesce == group) return

        group = coalesce
        undo.addLast(previous)

        if (undo.size > DEPTH) undo.removeFirst()
    }

    fun seal() {
        group = null
    }

    /** The card one step back, or forward, from [current]; null when there is none. */
    fun travel(current: QuoteCard, back: Boolean): QuoteCard? = if (back) undo(current) else redo(current)

    fun undo(current: QuoteCard): QuoteCard? = undo.removeLastOrNull()?.also {
        group = null
        redo.addLast(current)
    }

    fun redo(current: QuoteCard): QuoteCard? = redo.removeLastOrNull()?.also {
        group = null
        undo.addLast(current)
    }
}

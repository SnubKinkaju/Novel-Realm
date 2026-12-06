package com.novelrealm.mobile.core.ui.navigation

/**
 * The entries whose screens stay composed, those [near] the top first, then the ones leaving the back stack: every
 * entry the host shows, and, among those [composed] already, the ones [near] the top. [near] holds the start of the
 * back stack, the shell that almost every move goes back to, and its two top entries. A covered entry is never
 * composed afresh, so that a move never pays for a screen nobody sees.
 */
internal fun <E> keptEntries(near: List<E>, shown: List<E>, composed: Set<E>, retained: (E) -> Boolean): List<E> {
    val leaving = shown.filterNot { it in near }

    return (near + leaving).filter { entry -> retained(entry) && (entry in shown || entry in composed) }
}

/** The entries the host draws: those in a transition or on screen, and the top one before its transition starts. */
internal fun <E : Any> shownEntries(top: E?, visible: List<E>): List<E> = (visible + listOfNotNull(top)).distinct()

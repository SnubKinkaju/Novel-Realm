package com.novelrealm.mobile.core.data.communitypick

/**
 * The shelves a member may share on their profile, which the server names by its ids: a shelf made on the phone has
 * none until the sync sends it, so the sync is flushed first when one lacks it. A shelf still without one is left out.
 */
class SharedShelves(private val picks: CommunityPickRepository, private val flush: suspend () -> Unit) {

    suspend fun await(): List<PickShelf> {
        val shelves = picks.shelves()

        if (shelves.all { it.serverCategoryId != null }) return shelves

        flush()

        return picks.shelves().filter { it.serverCategoryId != null }
    }
}

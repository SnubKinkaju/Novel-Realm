package com.novelrealm.mobile.app.recents

import kotlinx.coroutines.flow.count
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class RecentsScreenTest {

    @Test
    fun aScrollRequestReachesOnlyTheListShown() = runTest {
        var shown = RecentsTab.Updates.ordinal
        val requests = flow {
            emit(Unit)
            shown = RecentsTab.History.ordinal
            emit(Unit)
            emit(Unit)
        }

        val updates = requests.whileShown(RecentsTab.Updates) { shown }.count()
        shown = RecentsTab.Updates.ordinal

        val history = requests.whileShown(RecentsTab.History) { shown }.count()

        assertEquals(1 to 2, updates to history)
    }
}

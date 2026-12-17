package com.novelrealm.mobile.app.navigation.library

import com.novelrealm.mobile.feature.download.queue.DownloadQueueRoute
import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryDestinationsTest {
    @Test
    fun theLibraryOpensTheQueueDirectlyEvenWithoutRefreshActions() {
        val opened = mutableListOf<Any>()
        val navigation = libraryNavigation { opened += it }

        navigation.onOpenDownloadQueue()

        assertEquals(listOf<Any>(DownloadQueueRoute), opened)
    }
}

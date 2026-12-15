package com.novelrealm.mobile.feature.novel.detail

import com.novelrealm.mobile.feature.novel.download.DownloadAmount
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NovelDetailRouteTest {

    @Test
    fun theRequestOfASitesPageComesBackFromTheRoute() {
        val asked = NovelPageRequest(download = DownloadAmount.CUSTOM, count = 7)

        assertEquals(asked, asked.routeOf(12).request)
        assertEquals(NovelPageRequest(filters = true), NovelPageRequest(filters = true).routeOf(12).request)
    }

    @Test
    fun aRouteOpenedFromElsewhereAsksNothing() {
        assertNull(NovelDetailRoute(12).request)
    }
}

package com.novelrealm.mobile.app.recents

import com.novelrealm.mobile.core.designsystem.pager.NrPageBar
import com.novelrealm.mobile.feature.download.queue.DownloadQueueRoute
import com.novelrealm.mobile.feature.novel.overview.NovelRoute
import com.novelrealm.mobile.feature.reader.chapter.ReaderRoute
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class RecentsLinksTest {

    private val opened = mutableListOf<Any>()

    private val bars = mutableListOf<NrPageBar>()

    private val page = RecentsPage(flowOf(Unit), { bars += it }, { true })

    private val links = RecentsLinks(open = { opened += it })

    @Test
    fun aChapterOfUpdatesOpensInTheReaderAndItsCoverOnTheNovelPage() {
        val navigation = links.updates(page)

        navigation.onOpenChapter(7)
        navigation.onOpenNovel(3)

        assertEquals(listOf(ReaderRoute(7), NovelRoute(3, fromSource = false)), opened)
        assertNotSame(page.reselect, navigation.scrollToTop)
        assertSame(links.selection, navigation.selection)
    }

    @Test
    fun aReadingOfHistoryOpensInTheReaderAndItsCoverOnTheNovelPage() {
        val navigation = links.history(page)
        val bar = NrPageBar()

        navigation.onOpenChapter(9)
        navigation.onOpenNovel(4)
        navigation.onBar(bar)

        assertEquals(listOf(ReaderRoute(9), NovelRoute(4, fromSource = false)), opened)
        assertSame(bar, bars.single())
        assertSame(page.reselect, navigation.reselect)
    }

    @Test
    fun aNewTapOnTheTabOpensTheDownloadQueueFromUpdatesAndLeavesHistoryToItsScreen() {
        links.reselect(RecentsTab.Updates)?.invoke()

        assertEquals(listOf<Any>(DownloadQueueRoute), opened)
        assertNull(links.reselect(RecentsTab.History))
    }
}

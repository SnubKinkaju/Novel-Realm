package com.novelrealm.mobile.feature.inbox.feed

import org.junit.Assert.assertEquals
import org.junit.Test

class InboxCardTest {

    @Test
    fun theMetaLineLeavesNoSeparatorWhereAPartIsMissing() {
        assertEquals("Dune  ·  Chap. 3  ·  hier", metaText("Dune", "Chap. 3", "hier"))
        assertEquals("Chap. 3", metaText(null, "Chap. 3", ""))
        assertEquals("", metaText("", null))
    }
}

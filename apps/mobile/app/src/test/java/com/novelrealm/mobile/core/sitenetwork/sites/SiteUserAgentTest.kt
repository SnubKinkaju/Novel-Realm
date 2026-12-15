package com.novelrealm.mobile.core.sitenetwork.sites

import org.junit.Assert.assertEquals
import org.junit.Test

private fun chrome(version: Int) = "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) " +
    "Chrome/$version.0.0.0 Mobile Safari/537.36"

class SiteUserAgentTest {

    @Test
    fun theDefaultPresentsTheWebViewsChromeNeverUnderTheFloor() {
        assertEquals(chrome(152), SiteUserAgent({ 152 }).default())
        assertEquals(chrome(149), SiteUserAgent({ 120 }).default())
        assertEquals(chrome(149), SiteUserAgent({ null }).default())
    }

    @Test
    fun theIndexOfTheExtensionsRaisesTheFloor() {
        val userAgent = SiteUserAgent({ 150 })

        userAgent.setChromeVersionFloor(155)

        assertEquals(chrome(155), userAgent.default())

        userAgent.setChromeVersionFloor(0)

        assertEquals(chrome(155), userAgent.default())
    }

    @Test
    fun theMembersOwnUserAgentReplacesTheDefaultUnlessBlank() {
        assertEquals("Member agent", SiteUserAgent({ 150 }) { " Member agent " }.current())
        assertEquals(chrome(150), SiteUserAgent({ 150 }) { "  " }.current())
        assertEquals(chrome(150), SiteUserAgent({ 150 }).current())
    }
}

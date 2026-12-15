package com.novelrealm.mobile.core.sitenetwork.images

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SiteHostsTest {

    private val hosts = SiteHosts(
        mapOf(
            "alpha" to listOf("https://www.alpha.example", "https://alpha-mirror.example"),
            "beta" to listOf("https://beta.blog.example"),
            "shared" to listOf("https://alpha.example"),
        ),
    )

    @Test
    fun aHostOfTheAddressOrOfAMirrorIsOfItsSiteWithOrWithoutWww() {
        assertEquals("alpha", hosts.siteAt("www.alpha.example"))
        assertEquals("alpha", hosts.siteAt("alpha.example"))
        assertEquals("alpha", hosts.siteAt("alpha-mirror.example"))
    }

    @Test
    fun aHostUnderTheHostOfASiteIsOfThatSite() {
        assertEquals("alpha", hosts.siteAt("cdn.alpha.example"))
        assertEquals("beta", hosts.siteAt("img.beta.blog.example"))
    }

    @Test
    fun aHostBesideASiteUnderTheSameParentIsOfNoSite() {
        assertNull(hosts.siteAt("gamma.blog.example"))
        assertNull(hosts.siteAt("blog.example"))
        assertNull(hosts.siteAt("example"))
    }

    @Test
    fun theFirstSiteKeepsAHostTwoSitesDeclare() {
        assertEquals("alpha", hosts.siteAt("alpha.example"))
        assertEquals("alpha", hosts.siteAt("cdn.alpha.example"))
    }

    @Test
    fun anAddressThatDoesNotReadGivesItsSiteNoHost() {
        assertNull(SiteHosts(mapOf("broken" to listOf("not an address"))).siteAt("not an address"))
    }
}

package com.novelrealm.mobile.core.sitenetwork.dns

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.dnsoverhttps.DnsOverHttps
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private val IP_LITERAL = Regex("""^[0-9.]+$|^[0-9a-f:]+$""")

class DohProviderTest {

    @Test
    fun eachProviderKeepsTheIdMihonStoresForIt() {
        assertEquals((1..12).toList(), DohProvider.entries.map { it.id })
        assertEquals(DohProvider.ADGUARD, DohProvider.fromId(3))
        assertEquals(DohProvider.SHECAN, DohProvider.fromId(12))
    }

    @Test
    fun noProviderAnswersForMihonsDisabledIdOrAnUnknownOne() {
        assertNull(DohProvider.fromId(-1))
        assertNull(DohProvider.fromId(13))
    }

    @Test
    fun eachProviderIsAnHttpsAddressReachedByAddressesWrittenHere() {
        DohProvider.entries.forEach { provider ->
            assertEquals(provider.name, "https", provider.url.toHttpUrlOrNull()?.scheme)
            assertTrue(provider.name, provider.bootstrap.isNotEmpty())
            assertTrue(provider.name, provider.bootstrap.all { IP_LITERAL.matches(it) })
        }
    }

    @Test
    fun theClientResolvesThroughTheChosenProvider() {
        val client = OkHttpClient.Builder().dnsOverHttps(DohProvider.QUAD9).build()

        assertEquals("https://dns.quad9.net/dns-query", (client.dns as? DnsOverHttps)?.url.toString())
    }
}

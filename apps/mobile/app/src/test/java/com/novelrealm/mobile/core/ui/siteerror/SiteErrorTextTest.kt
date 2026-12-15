package com.novelrealm.mobile.core.ui.siteerror

import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.data.source.http.HttpException
import com.novelrealm.mobile.core.designsystem.text.UiText
import com.novelrealm.mobile.core.sitenetwork.sites.BrowserCheckException
import com.novelrealm.mobile.core.sitenetwork.sites.CloudflareChallengeException
import com.novelrealm.mobile.core.sitenetwork.sites.CloudflareSolveException
import com.novelrealm.mobile.core.sitenetwork.sites.SiteException
import com.novelrealm.mobile.core.sitenetwork.sites.SiteRateLimitedException
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private const val PAGE = "https://lumiere.example.org/novels/a"

class SiteErrorTextTest {

    @Test
    fun cloudflareSendsTheMemberToTheWebViewAndOnlyCloudflareDoes() {
        val challenge = CloudflareChallengeException(PAGE)
        val solve = CloudflareSolveException(PAGE, CloudflareSolveException.Reason.FAILED)

        assertEquals(UiText.Resource(R.string.error_site_cloudflare_message), siteErrorText(challenge))
        assertEquals(UiText.Resource(R.string.error_site_cloudflare_message), siteErrorText(solve))
        assertTrue(solve.solvedInWebView())
        assertFalse(HttpException(500, PAGE).solvedInWebView())
    }

    @Test
    fun theCheckOfAnubisSendsTheMemberToTheWebViewAsCloudflareDoes() {
        val check = BrowserCheckException(PAGE)

        assertEquals(UiText.Resource(R.string.error_site_cloudflare_message), siteErrorText(check))
        assertTrue(check.solvedInWebView())
    }

    @Test
    fun aSiteErrorNamesItsHostAndTheOthersSayWhatFailed() {
        assertEquals(UiText.Resource(R.string.error_site_rate_limited_message),
            siteErrorText(SiteRateLimitedException(PAGE, null)))
        assertEquals(UiText.Resource(R.string.error_site_unreadable_message, listOf("lumiere.example.org")),
            siteErrorText(SiteException(PAGE, "no chapter list")))
        assertEquals(UiText.Resource(R.string.error_site_connection_message), siteErrorText(IOException("offline")))
        assertEquals(UiText.Resource(R.string.error_site_failed_message), siteErrorText(IllegalStateException("parse")))
    }

    @Test
    fun anHttpStatusIsNamedWithTheWebViewToCheckTheSiteIn() {
        assertEquals(UiText.Resource(R.string.error_site_http_message, listOf(403)),
            siteErrorText(HttpException(403, PAGE)))
    }
}

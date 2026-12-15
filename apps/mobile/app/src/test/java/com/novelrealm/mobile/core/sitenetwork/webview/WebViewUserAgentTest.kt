package com.novelrealm.mobile.core.sitenetwork.webview

import org.junit.Assert.assertEquals
import org.junit.Test

class WebViewUserAgentTest {

    @Test
    fun chrome120SendsTheGreaseBrandFirst() {
        assertEquals(
            listOf(
                BrandVersion("Not_A Brand", "8", "8.0.0.0"),
                BrandVersion("Chromium", "120", "120.0.6099.43"),
                BrandVersion("Google Chrome", "120", "120.0.6099.43"),
            ),
            chromeBrandVersions(120, "120.0.6099.43"),
        )
    }

    @Test
    fun chrome131SendsTheBrandsInTheOrderItsVersionGives() {
        assertEquals(
            listOf(
                BrandVersion("Google Chrome", "131", "131.0.0.0"),
                BrandVersion("Chromium", "131", "131.0.0.0"),
                BrandVersion("Not_A Brand", "24", "24.0.0.0"),
            ),
            chromeBrandVersions(131, "131.0.0.0"),
        )
    }
}

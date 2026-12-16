package com.novelrealm.mobile.core.data.source.index

import org.junit.Assert.assertEquals
import org.junit.Test

private fun siteFile(key: String, language: String) =
    """{"schema":1,"revision":1,"minAppEngine":1,"key":"$key","name":"Archive","language":"$language",""".plus(
        """"baseUrl":"https://archiveofourown.org","kotlin":"ArchiveOfOurOwn"}""",
    ).encodeToByteArray()

private val INDEX = """
    {"schema":1,"revision":7,"minAppEngine":1,"sites":[
      {"key":"archiveofourown","path":"sites/en/archiveofourown.json","revision":1,"minAppEngine":1,"sha256":"a"},
      {"key":"archiveofourown-fr","path":"sites/fr/archiveofourown-fr.json","revision":1,"minAppEngine":1,
       "sha256":"b","identity":"archiveofourown"}
    ]}
""".trimIndent().encodeToByteArray()

class ExtensionCatalogTest {

    private val catalog = assembleCatalog(
        indexes = listOf(ExtensionDecoder.index(INDEX)),
        bytesOf = { entry -> siteFile(entry.key, if (entry.key.endsWith("-fr")) "fr" else "en") },
        hasIcon = { false },
    )

    @Test
    fun aVariantKeyMapsToItsFamily() {
        assertEquals("archiveofourown", catalog.familyOf("archiveofourown-fr"))
    }

    @Test
    fun aSiteWithoutIdentityIsItsOwnFamily() {
        assertEquals("archiveofourown", catalog.familyOf("archiveofourown"))
        assertEquals("unknown-site", catalog.familyOf("unknown-site"))
    }
}

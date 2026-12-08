package com.novelrealm.mobile.core.data.offline

import com.novelrealm.mobile.core.data.session.AccountKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

private val READER = AccountKey("7", alias = "pseudo-Lea")
private val OTHER = AccountKey("8")

class AccountFoldersTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val folders by lazy { AccountFolders(folder.root) }

    private fun file(path: String, text: String = "") = File(folder.root, path).apply {
        parentFile?.mkdirs()
        writeText(text)
    }

    @Test
    fun eachAccountHasItsOwnFolderAndQueueAndNoneIsWrittenSignedOut() {
        assertEquals(File(folder.root, "downloads/accounts/7"), folders.chapters(READER))
        assertEquals(File(folder.root, "download-queues/8.journal"), folders.queue(OTHER))
        assertNull(folders.queue(null))
        assertFalse(folders.chapters(null).exists())
    }

    @Test
    fun theDownloadsKeptBeforeAccountsGoOnceToTheFirstAccount() {
        file("downloads/3/1.json", "chapitre")
        file("download-queue.journal", "{}\n")

        val chapters = folders.chapters(READER)
        val queue = folders.queue(READER)

        assertEquals("chapitre", File(chapters, "3/1.json").readText())
        assertEquals("{}\n", queue?.readText())
        assertFalse(File(folders.chapters(OTHER), "3").exists())
        assertFalse(folders.queue(OTHER)?.exists() ?: true)
    }

    @Test
    fun whatAnAccountKeptUnderItsPseudoGoesToItsId() {
        file("downloads/accounts/pseudo-Lea/3/1.json", "chapitre")
        file("download-queues/pseudo-Lea.journal", "{}\n")

        assertTrue(File(folders.chapters(READER), "3/1.json").isFile)
        assertTrue(folders.queue(READER)?.isFile ?: false)
    }

    @Test
    fun aDeletedAccountLosesItsChaptersAndItsQueueOnly() {
        file("downloads/accounts/7/3/1.json")
        file("download-queues/7.journal")
        file("downloads/accounts/8/3/1.json")

        folders.delete(READER)

        assertFalse(File(folder.root, "downloads/accounts/7").exists())
        assertFalse(File(folder.root, "download-queues/7.journal").exists())
        assertTrue(File(folder.root, "downloads/accounts/8/3/1.json").isFile)
    }
}

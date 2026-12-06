package com.novelrealm.mobile

import com.novelrealm.mobile.core.data.offline.AccountFolders
import com.novelrealm.mobile.core.data.session.AccountKey
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

private val XML_FOLDER = File("src/main/res/xml")

/**
 * The cloud backup holds 25 MB per app, and past it the whole backup fails: what may grow past it stays out, the same
 * in the rules of Android 12 and later and in those of Android 11 and earlier.
 */
class BackupRulesGateTest {

    private fun excludes(file: String, section: String?): Set<String> {
        val document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File(XML_FOLDER, file))
        val root = section?.let { document.getElementsByTagName(it).item(0) as Element } ?: document.documentElement
        val rules = root.getElementsByTagName("exclude")

        return (0 until rules.length).map { rules.item(it) as Element }
            .map { "${it.getAttribute("domain")}:${it.getAttribute("path")}" }
            .toSet()
    }

    @Test
    fun bothFormatsKeepTheSameFilesOutOfTheCloud() {
        assertEquals(excludes("data_extraction_rules.xml", "cloud-backup"), excludes("backup_rules.xml", null))
    }

    @Test
    fun theDownloadsTheirQueuesTheMessagesAndThePendingProgressStayOutOfTheCloud() {
        val folders = AccountFolders(File("files"))
        val account = AccountKey("7")
        val cloud = excludes("data_extraction_rules.xml", "cloud-backup")
        val firstFolder = { file: File -> "file:" + file.relativeTo(File("files")).path.substringBefore('/') }

        assertTrue(firstFolder(folders.chapters(account)) in cloud)
        assertTrue(firstFolder(checkNotNull(folders.queue(account))) in cloud)
        assertTrue(cloud.containsAll(setOf("file:download-queue.journal", "file:messaging",
            "sharedpref:pending-progress.xml")))
    }

    @Test
    fun aTransferToANewPhoneKeepsTheDownloads() {
        assertTrue(excludes("data_extraction_rules.xml", "device-transfer").none { it.startsWith("file:download") })
    }
}

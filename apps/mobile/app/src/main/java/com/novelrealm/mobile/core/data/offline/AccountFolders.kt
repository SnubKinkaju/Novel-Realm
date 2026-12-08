package com.novelrealm.mobile.core.data.offline

import com.novelrealm.mobile.core.data.session.AccountKey
import java.io.File

private const val DOWNLOADS = "downloads"
private const val ACCOUNTS = "accounts"
private const val SIGNED_OUT = "signed-out"
private const val QUEUES = "download-queues"
private const val QUEUE_SUFFIX = ".journal"
private const val LEGACY_QUEUE = "download-queue.journal"

/**
 * Where each account keeps its downloads in the private files [filesDir]: its chapters under
 * `downloads/accounts/<account>/`, its queue in `download-queues/<account>.journal`. The next member of the phone never
 * sees them, and the member who comes back finds them, after an expired token too. What the versions before accounts
 * kept, the novels right under `downloads/` and `download-queue.journal`, goes once to the first account that opens
 * its folders; what an account kept under its pseudo goes to its id. Every call blocks on the disk.
 */
class AccountFolders(private val filesDir: File) {

    private val downloads = File(filesDir, DOWNLOADS)

    /** The folder of the chapters of [account]; signed out, a folder nothing is written to. */
    fun chapters(account: AccountKey?): File {
        if (account == null) return File(downloads, SIGNED_OUT)

        val folder = chaptersOf(account.name)
        val legacyNovels = downloads.listFiles().orEmpty().filter { it.isDirectory && it.name.toLongOrNull() != null }

        account.alias?.let(::chaptersOf)?.takeIf { it.isDirectory && !folder.exists() }?.renameTo(folder)

        if (legacyNovels.isNotEmpty()) folder.mkdirs()
        legacyNovels.forEach { novel -> novel.renameTo(File(folder, novel.name)) }

        return folder
    }

    /** The journal of the queue of [account], in a folder that exists, which an append needs; signed out, none. */
    fun queue(account: AccountKey?): File? {
        if (account == null) return null

        val journal = queueOf(account.name)
        val formers = listOfNotNull(account.alias?.let(::queueOf), File(filesDir, LEGACY_QUEUE))
        val former = formers.firstOrNull(File::isFile)

        journal.parentFile?.mkdirs()

        if (former != null && !journal.exists()) former.renameTo(journal)

        return journal
    }

    /** The account was deleted: its chapters and its queue go. */
    fun delete(account: AccountKey) {
        chaptersOf(account.name).deleteRecursively()
        queueOf(account.name).delete()
    }

    private fun chaptersOf(name: String) = File(File(downloads, ACCOUNTS), name)

    private fun queueOf(name: String) = File(File(filesDir, QUEUES), "$name$QUEUE_SUFFIX")
}

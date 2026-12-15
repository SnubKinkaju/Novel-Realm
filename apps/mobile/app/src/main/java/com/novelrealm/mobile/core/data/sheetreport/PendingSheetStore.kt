package com.novelrealm.mobile.core.data.sheetreport

import com.novelrealm.client.model.SheetReportRequest
import com.novelrealm.mobile.core.data.session.AccountKey
import com.novelrealm.mobile.core.data.session.SessionScoped
import java.io.File
import java.io.IOException
import java.math.BigDecimal
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.modules.SerializersModule

/** The sheets one account keeps at most; a newer one pushes the oldest out. */
private const val KEPT_SHEETS = 20

private const val FILE_SUFFIX = ".json"
private const val WRITING_SUFFIX = ".writing"

/** The calls still to send of one sheet, the first naming its page. */
typealias PendingSheet = List<SheetReportRequest>

/** The page a sheet reports: its source and its address there. */
internal val PendingSheet.page: Pair<String, String> get() = first().source to first().address

/**
 * The reports the server did not take for now, kept on the device until it does, as the progress of the reader: each
 * sheet as the calls it still has to send, the latest report of a page replacing an earlier one. Each account keeps its
 * own, in a file of [folder]; [waiting] says whether the account signed in has some, read in [scope] as its session
 * starts. A change names the account it was made under, so that one arriving after the session ended still lands in
 * its file.
 */
class PendingSheetStore(
    private val folder: File,
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher,
) : SessionScoped {

    private val lock = Mutex()
    private val state = MutableStateFlow(false)

    /** The account signed in, whose sheets [waiting] tells of; null when signed out. */
    @Volatile var account: AccountKey? = null
        private set

    /** The account whose file [state] tells of since it was read: forgetting a page while none waits reads no file. */
    @Volatile private var readFor: AccountKey? = null

    val waiting: StateFlow<Boolean> = state.asStateFlow()

    suspend fun keep(sheet: PendingSheet, owner: AccountKey? = account) {
        if (sheet.isEmpty()) return

        change(owner) { sheets -> (sheets.filterNot { it.page == sheet.page } + listOf(sheet)).takeLast(KEPT_SHEETS) }
    }

    /** Forgets what waits for [page]; when nothing waits for the account signed in, as after most reports, at once. */
    suspend fun forget(page: Pair<String, String>, owner: AccountKey? = account) =
        change(owner, unlessNoneWait = true) { sheets -> sheets.filterNot { it.page == page } }

    /** The sheets that wait for [owner], the oldest first. */
    suspend fun sheets(owner: AccountKey): List<PendingSheet> = lock.withLock { read(owner) }

    override fun onSessionStarted(account: AccountKey) {
        this.account = account
        readFor = null
        state.value = false
        scope.launch { load(account) }
    }

    override fun onSessionEnded() {
        account = null
        readFor = null
        state.value = false
    }

    override fun onAccountDeleted(account: AccountKey) {
        fileOf(account).delete()
    }

    /** Signed out, a report has no account to wait for. */
    private suspend fun change(
        owner: AccountKey?,
        unlessNoneWait: Boolean = false,
        update: (List<PendingSheet>) -> List<PendingSheet>,
    ) {
        if (owner == null) return

        lock.withLock {
            val shown = owner == readFor && owner == account

            if (unlessNoneWait && shown && !state.value) return

            val sheets = update(read(owner))

            write(owner, sheets)

            if (owner == account) state.value = sheets.isNotEmpty()
        }
    }

    private suspend fun load(owner: AccountKey) = lock.withLock {
        val any = read(owner).isNotEmpty()

        if (owner == account) {
            state.value = any
            readFor = owner
        }
    }

    private suspend fun read(owner: AccountKey): List<PendingSheet> = withContext(ioDispatcher) {
        val file = fileOf(owner)

        try {
            if (file.exists()) pendingJson.decodeFromString(sheetsSerializer, file.readText()) else emptyList()
        } catch (_: IOException) {
            emptyList()
        } catch (_: SerializationException) {
            emptyList()
        }
    }

    // Written aside then renamed, so that a process killed while it writes leaves the previous list whole.
    private suspend fun write(owner: AccountKey, sheets: List<PendingSheet>) = withContext(ioDispatcher) {
        val file = fileOf(owner)

        if (sheets.isEmpty()) {
            file.delete()

            return@withContext
        }

        folder.mkdirs()

        val writing = File(folder, file.name + WRITING_SUFFIX)

        writing.writeText(pendingJson.encodeToString(sheetsSerializer, sheets))
        writing.renameTo(file)
    }

    private fun fileOf(owner: AccountKey) = File(folder, owner.name + FILE_SUFFIX)
}

private val pendingJson = Json {
    ignoreUnknownKeys = true
    serializersModule = SerializersModule { contextual(BigDecimal::class, DecimalNumberSerializer) }
}

private val sheetsSerializer = ListSerializer(ListSerializer(SheetReportRequest.serializer()))

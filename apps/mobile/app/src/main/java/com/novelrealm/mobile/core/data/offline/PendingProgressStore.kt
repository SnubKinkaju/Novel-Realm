package com.novelrealm.mobile.core.data.offline

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.novelrealm.mobile.core.data.session.AccountKey
import com.novelrealm.mobile.core.data.session.SessionScoped
import com.novelrealm.mobile.core.data.session.adoptFor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

private const val FILE_NAME = "pending-progress"
private const val KEY_PENDING = "pending"

/** The reading progress made with no network, by chapter: what the server must still hear, once. */
@Serializable
data class PendingProgress(
    val chapterId: Long,
    val opened: Boolean = false,
    val finished: Boolean = false,
    /** The last position saved, from 0 to 100; null when only an opening or a finish waits. */
    val percent: Int? = null,
)

/**
 * The reading progress the server could not receive, kept on the device until the network is back. A chapter keeps
 * one entry: a later position replaces an earlier one, and a finish outlives the positions that follow it.
 *
 * Each account keeps its own list, which [pending] shows while it is signed in: the next member of the phone never
 * sends it, and the account finds it again at its next sign-in, after an expired token too. A change names the
 * account it was made under, so that one arriving after the session ended still lands in its list.
 */
class PendingProgressStore internal constructor(private val storage: SharedPreferences) : SessionScoped {

    constructor(context: Context) : this(context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE))

    private val state = MutableStateFlow<List<PendingProgress>>(emptyList())

    /** The account signed in, whose list [pending] shows; null when signed out. */
    @Volatile var account: AccountKey? = null
        private set

    val pending: StateFlow<List<PendingProgress>> = state.asStateFlow()

    fun opened(chapterId: Long, owner: AccountKey? = account) = change(owner, chapterId) { it.copy(opened = true) }

    fun finished(chapterId: Long, owner: AccountKey? = account) =
        change(owner, chapterId) { it.copy(finished = true, percent = null) }

    fun positioned(chapterId: Long, percent: Int, owner: AccountKey? = account) =
        change(owner, chapterId) { it.copy(percent = percent) }

    /** What [sent] carried reached the server; what came for the chapter since stays. */
    @Synchronized
    fun delivered(sent: PendingProgress, owner: AccountKey) = save(owner, read(owner).mapNotNull { entry ->
        if (entry.chapterId != sent.chapterId) return@mapNotNull entry

        entry.copy(
            opened = entry.opened && !sent.opened,
            finished = entry.finished && !sent.finished,
            percent = entry.percent.takeUnless { it == sent.percent },
        ).takeIf { it.opened || it.finished || it.percent != null }
    })

    /** A position the server took directly makes an older one waiting here obsolete. */
    @Synchronized
    fun positionSent(chapterId: Long, owner: AccountKey? = account) {
        if (owner == null) return

        save(owner, read(owner).mapNotNull { entry ->
            if (entry.chapterId != chapterId) entry else entry.copy(percent = null).takeIf { it.opened || it.finished }
        })
    }

    @Synchronized
    override fun onSessionStarted(account: AccountKey) {
        storage.adoptFor(account, KEY_PENDING, ::keyOf)
        state.value = storage.pendingOf(account)
        this.account = account
    }

    @Synchronized
    override fun onSessionEnded() {
        account = null
        state.value = emptyList()
    }

    @Synchronized
    override fun onAccountDeleted(account: AccountKey) {
        storage.edit { remove(keyOf(account.name)) }
    }

    /** Signed out, a change has no account to wait for: no request leaves without one. */
    @Synchronized
    private fun change(owner: AccountKey?, chapterId: Long, update: (PendingProgress) -> PendingProgress) {
        if (owner == null) return

        val entries = read(owner)
        val current = entries.firstOrNull { it.chapterId == chapterId } ?: PendingProgress(chapterId)
        val changed = update(current).let { if (it.finished) it.copy(percent = null) else it }

        save(owner, entries.filterNot { it.chapterId == chapterId } + changed)
    }

    private fun save(owner: AccountKey, entries: List<PendingProgress>) {
        if (owner == account) state.value = entries
        storage.edit { putString(keyOf(owner.name), pendingJson.encodeToString(listSerializer, entries)) }
    }

    private fun read(owner: AccountKey): List<PendingProgress> =
        if (owner == account) state.value else storage.pendingOf(owner)
}

private val pendingJson = Json { ignoreUnknownKeys = true }
private val listSerializer = ListSerializer(PendingProgress.serializer())

private fun keyOf(account: String) = "$KEY_PENDING.$account"

private fun SharedPreferences.pendingOf(owner: AccountKey): List<PendingProgress> = try {
    getString(keyOf(owner.name), null)?.let { pendingJson.decodeFromString(listSerializer, it) }.orEmpty()
} catch (_: SerializationException) {
    emptyList()
}

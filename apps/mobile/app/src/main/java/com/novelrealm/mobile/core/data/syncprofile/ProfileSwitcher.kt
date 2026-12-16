package com.novelrealm.mobile.core.data.syncprofile

import com.novelrealm.mobile.core.database.profile.DatabaseHandler
import com.novelrealm.mobile.core.database.profile.ProfileDatabase
import com.novelrealm.mobile.core.database.profile.ProfileKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** What a switch of profile does around the database: the jobs and the notifications of the profiles, and the task. */
interface ProfileSteps {
    /** Cancels the jobs of [profile] and returns once none runs, the sync included. */
    suspend fun stop(profile: ProfileKey)

    /** Cancels the notifications of [profile]: their actions name rows of its database. */
    fun closing(profile: ProfileKey) = Unit

    /** Runs [block], which closes and opens the database, while no sync runs. */
    suspend fun withoutSync(block: suspend () -> Unit) = block()

    /** Schedules the jobs of [profile], just opened. */
    fun start(profile: ProfileKey)

    /** The signed-out profile's reading joined the account at its first sign-in: the member is told in one line. */
    fun joined() = Unit

    /** Starts the activity again in a new task, so that no screen of the other profile's rows comes back. */
    fun restart() = Unit
}

/**
 * Opens the database of the profile the session names and switches it when the session changes (plan 2.12), in this
 * order: the queued writes land in the profile they were made in; its jobs stop, the sync among them; its
 * notifications go; its database closes; the signed-out profile joins the account at its first sign-in, which the
 * member is told of; the other database opens; its jobs start; the activity starts again with a fresh task. A deleted
 * account's file goes once closed. One switch runs at a time.
 */
class ProfileSwitcher(
    private val profiles: ProfileDatabase,
    private val handler: DatabaseHandler,
    private val writes: ProfileWrites,
    private val firstSignIn: FirstSignIn,
    private val files: ProfileFiles,
    private val steps: ProfileSteps,
) {

    private val mutex = Mutex()
    private var deleted: ProfileKey? = null

    /** Follows the account of the session, null when signed out. */
    fun follow(scope: CoroutineScope, accounts: Flow<ProfileKey>) {
        scope.launch { accounts.distinctUntilChanged().collect { switchTo(it) } }
    }

    suspend fun switchTo(target: ProfileKey) = mutex.withLock {
        val current = profiles.session.value?.key

        if (current == target) return@withLock

        var joined = false

        writes.drainThen {
            current?.let { steps.stop(it) }
            current?.let { steps.closing(it) }
            steps.withoutSync { joined = reopen(current, target) }
        }

        steps.start(target)

        if (joined) steps.joined()

        if (current != null) steps.restart()
    }

    /**
     * The account [profile] was deleted: its file goes, at once when it is closed already, else once the end of the
     * session closed it.
     */
    suspend fun accountDeleted(profile: ProfileKey) = mutex.withLock {
        if (profiles.session.value?.key == profile) deleted = profile else files.delete(profile)
    }

    /** Closes [current] and opens [target]; true when the signed-out profile joined the account instead. */
    private suspend fun reopen(current: ProfileKey?, target: ProfileKey): Boolean {
        if (current != null) profiles.close()

        if (current != null && current == deleted) {
            files.delete(current)
            deleted = null
        }

        val joined = target is ProfileKey.Account && firstSignIn.join(target, handler)

        if (!joined) profiles.open(target)

        return joined
    }
}

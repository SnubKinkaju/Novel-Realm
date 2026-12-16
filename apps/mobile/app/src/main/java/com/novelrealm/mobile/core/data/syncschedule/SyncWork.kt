package com.novelrealm.mobile.core.data.syncschedule

import android.content.Context
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.ListenableWorker
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.PeriodicWorkRequest
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.novelrealm.mobile.core.database.profile.ProfileKey
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first

/** The input of a profile's job: the profile it belongs to, dropped when another one is open. */
const val KEY_PROFILE = "profile"
const val KEY_ATTEMPT = "attempt"

private const val PERIODIC_HOURS = 6L

/** The jobs of the sync, by profile: WorkManager on the phone, a recording in the tests. */
interface SyncWork {

    /** A sync of [profile] after [delayMillis], after the one running if any. */
    fun sync(profile: ProfileKey, delayMillis: Long, attempt: Int)

    /** The sync every six hours on a network, while [profile] is open. */
    fun syncPeriodically(profile: ProfileKey)

    /** The upload of the custom covers waiting to leave. */
    fun uploadCovers(profile: ProfileKey)

    /** Cancels every job of [profile] and returns once none of them runs. */
    suspend fun cancel(profile: ProfileKey)
}

/**
 * The jobs over WorkManager: each unique name and tag carries the profile key, so that one profile's job never runs
 * against another's database, and the switch of profile cancels them all at once.
 */
class WorkManagerSyncWork(
    context: Context,
    private val syncWorker: Class<out ListenableWorker>,
    private val coverWorker: Class<out ListenableWorker>,
) : SyncWork {

    private val workManager by lazy { WorkManager.getInstance(context.applicationContext) }

    private val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    override fun sync(profile: ProfileKey, delayMillis: Long, attempt: Int) {
        val request = OneTimeWorkRequest.Builder(syncWorker)
            .setConstraints(online)
            .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
            .setInputData(inputOf(profile, attempt))
            .addTag(tagOf(profile))
            .build()

        workManager.enqueueUniqueWork("sync-${profile.name}", ExistingWorkPolicy.APPEND_OR_REPLACE, request)
    }

    override fun syncPeriodically(profile: ProfileKey) {
        val request = PeriodicWorkRequest.Builder(syncWorker, PERIODIC_HOURS, TimeUnit.HOURS)
            .setConstraints(online)
            .setInputData(inputOf(profile, 0))
            .addTag(tagOf(profile))
            .build()

        workManager.enqueueUniquePeriodicWork("sync-periodic-${profile.name}", ExistingPeriodicWorkPolicy.KEEP, request)
    }

    override fun uploadCovers(profile: ProfileKey) {
        val request = OneTimeWorkRequest.Builder(coverWorker)
            .setConstraints(online)
            .setInputData(inputOf(profile, 0))
            .addTag(tagOf(profile))
            .build()

        workManager.enqueueUniqueWork("cover-upload-${profile.name}", ExistingWorkPolicy.APPEND_OR_REPLACE, request)
    }

    override suspend fun cancel(profile: ProfileKey) {
        val tag = tagOf(profile)

        workManager.cancelAllWorkByTag(tag)
        workManager.getWorkInfosByTagFlow(tag).first { infos -> infos.none { it.state == WorkInfo.State.RUNNING } }
    }

    private fun inputOf(profile: ProfileKey, attempt: Int): Data =
        Data.Builder().putString(KEY_PROFILE, profile.name).putInt(KEY_ATTEMPT, attempt).build()

    private fun tagOf(profile: ProfileKey): String = "sync-profile-${profile.name}"
}

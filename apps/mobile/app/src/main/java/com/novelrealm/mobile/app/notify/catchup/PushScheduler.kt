package com.novelrealm.mobile.app.notify.catchup

import android.content.Context
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailabilityLight
import java.util.concurrent.TimeUnit

private const val CATCH_UP_WORK = "notification-catch-up"
private const val SHADE_WORK = "notification-shade"
private const val OPENED_PUSH_WORK = "notification-opened"
private const val POLLING_WORK = "notification-polling"
private const val POLLING_MINUTES = 30L

/** Asks WorkManager for the catch-up, once or every half hour, on a network. */
class PushScheduler(context: Context) {

    private val appContext: Context = context.applicationContext

    private val online: Constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    /** A catch-up already waiting is kept: it reads from an older seq, which covers this one too. */
    fun catchUp(after: Long?) {
        val input = Data.Builder().apply { after?.let { putLong(CatchUpWorker.KEY_AFTER, it) } }.build()
        val request = OneTimeWorkRequestBuilder<CatchUpWorker>().setConstraints(online).setInputData(input).build()

        WorkManager.getInstance(appContext).enqueueUniqueWork(CATCH_UP_WORK, ExistingWorkPolicy.KEEP, request)
    }

    /** A newer read signal invalidates even a shade check already in flight. */
    fun reconcileShade() {
        val input = Data.Builder().putBoolean(CatchUpWorker.KEY_SHADE_ONLY, true).build()
        val request = OneTimeWorkRequestBuilder<CatchUpWorker>().setConstraints(online).setInputData(input).build()

        WorkManager.getInstance(appContext).enqueueUniqueWork(SHADE_WORK, ExistingWorkPolicy.REPLACE, request)
    }

    fun retryOpen(id: Long, account: Long?) {
        val input = Data.Builder()
            .putLong(OpenedPushWorker.KEY_ID, id)
            .putLong(OpenedPushWorker.KEY_ACCOUNT, account ?: OpenedPushWorker.NO_ACCOUNT)
            .build()
        val request = OneTimeWorkRequestBuilder<OpenedPushWorker>()
            .addTag(OPENED_PUSH_WORK).setConstraints(online).setInputData(input).build()

        WorkManager.getInstance(appContext).enqueueUniqueWork("$OPENED_PUSH_WORK-$id", ExistingWorkPolicy.KEEP, request)
    }

    /** The polling runs only while signed in, on a phone that no push reaches: one without Google Play services. */
    fun followSession(signedIn: Boolean) {
        val workManager = WorkManager.getInstance(appContext)

        if (signedIn && !hasPlayServices()) {
            val request = PeriodicWorkRequestBuilder<CatchUpWorker>(POLLING_MINUTES, TimeUnit.MINUTES)
                .setConstraints(online)
                .build()

            workManager.enqueueUniquePeriodicWork(POLLING_WORK, ExistingPeriodicWorkPolicy.KEEP, request)
        } else {
            workManager.cancelUniqueWork(POLLING_WORK)
        }

        if (!signedIn) {
            workManager.cancelUniqueWork(CATCH_UP_WORK)
            workManager.cancelUniqueWork(SHADE_WORK)
            workManager.cancelAllWorkByTag(OPENED_PUSH_WORK)
        }
    }

    private fun hasPlayServices(): Boolean =
        GoogleApiAvailabilityLight.getInstance().isGooglePlayServicesAvailable(appContext) == ConnectionResult.SUCCESS
}

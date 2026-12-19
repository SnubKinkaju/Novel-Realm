package com.novelrealm.mobile.app.notify.catchup

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

/** The work of the catch-up, once after dropped messages or every half hour without Google Play services. */
class CatchUpWorker(
    context: Context,
    parameters: WorkerParameters,
    private val catchUp: NotificationCatchUp,
    private val shade: NotificationShade,
) : CoroutineWorker(context, parameters) {

    override suspend fun doWork(): Result {
        if (inputData.getBoolean(KEY_DIRECT_ONLY, false)) {
            return if (shade.reconcileDirect()) Result.success() else Result.retry()
        }

        val after = inputData.getLong(KEY_AFTER, NO_CURSOR).takeIf { it != NO_CURSOR }

        val caughtUp = inputData.getBoolean(KEY_SHADE_ONLY, false) || catchUp.run(after)

        return if (shade.reconcile() && caughtUp) Result.success() else Result.retry()
    }

    internal companion object {
        /** The seq to read from, when the work was asked with one. */
        const val KEY_AFTER = "after"
        const val KEY_DIRECT_ONLY = "directOnly"
        const val KEY_SHADE_ONLY = "shadeOnly"
        const val NO_CURSOR = -1L
    }
}

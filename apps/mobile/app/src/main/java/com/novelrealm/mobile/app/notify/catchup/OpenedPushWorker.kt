package com.novelrealm.mobile.app.notify.catchup

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.novelrealm.mobile.core.data.notification.OpenedPushRepository

internal class OpenedPushWorker(
    context: Context,
    parameters: WorkerParameters,
    private val openedPushRepository: OpenedPushRepository,
) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val account = inputData.getLong(KEY_ACCOUNT, NO_ACCOUNT).takeUnless { it == NO_ACCOUNT }
        val id = inputData.getLong(KEY_ID, 0)

        return if (openedPushRepository.acknowledge(id, account)) Result.success() else Result.retry()
    }

    companion object {
        const val KEY_ID = "notificationId"
        const val KEY_ACCOUNT = "account"
        const val NO_ACCOUNT = -1L
    }
}

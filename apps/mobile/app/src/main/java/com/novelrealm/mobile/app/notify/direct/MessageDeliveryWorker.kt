package com.novelrealm.mobile.app.notify.direct

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ListenableWorker
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.novelrealm.mobile.core.data.messages.ConversationRepository
import com.novelrealm.mobile.core.data.session.SessionStore
import com.novelrealm.mobile.core.network.ApiResult
import java.net.HttpURLConnection.HTTP_INTERNAL_ERROR

class MessageDeliveryWorker private constructor(context: Context, params: WorkerParameters,
    private val session: SessionStore, private val conversations: ConversationRepository,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val account = inputData.getLong("account", 0)

        if (session.userId() != account) return Result.success()

        val result = conversations.delivered(inputData.getLong("conversation", 0), inputData.getLong("message", 0))
        val retry = result is ApiResult.Error && (result.code == null || result.code >= HTTP_INTERNAL_ERROR)

        return if (retry) Result.retry() else Result.success()
    }

    internal class Factory(private val session: SessionStore, private val conversations: ConversationRepository) :
        WorkerFactory() {
        override fun createWorker(appContext: Context, workerClassName: String,
            workerParameters: WorkerParameters): ListenableWorker? =

            if (workerClassName == MessageDeliveryWorker::class.java.name) {
                MessageDeliveryWorker(appContext, workerParameters, session, conversations)
            } else null
    }

    companion object {
        internal fun enqueue(context: Context, push: DirectPush) {
            val work = OneTimeWorkRequestBuilder<MessageDeliveryWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setInputData(workDataOf("account" to push.recipientId, "conversation" to push.conversationId,
                    "message" to push.messageId))
                .build()
            WorkManager.getInstance(context).enqueue(work)
        }
    }
}

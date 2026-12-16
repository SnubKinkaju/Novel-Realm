package com.novelrealm.mobile.core.data.startup

import android.content.Context
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters

/**
 * A factory of workers built when WorkManager first creates a worker, on one of its own threads. WorkManager asks the
 * app for its configuration on the main thread, from a broadcast as well as at a launch: the services the workers need
 * are then not built there.
 */
class DeferredWorkerFactory(build: () -> WorkerFactory) : WorkerFactory() {

    private val factory by lazy(build)

    override fun createWorker(appContext: Context, workerClassName: String, workerParameters: WorkerParameters):
        ListenableWorker? = factory.createWorker(appContext, workerClassName, workerParameters)
}

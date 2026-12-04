package com.novelrealm.mobile.core.data.notification

import android.content.Context
import com.google.android.gms.tasks.Task
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * The token of Firebase Cloud Messaging. A build without the Firebase values never initialized Firebase, and
 * `FirebaseMessaging.getInstance()` would throw there: the source then has no token, and the app no push.
 */
class FirebasePushTokenSource(context: Context) : PushTokenSource {

    private val appContext: Context = context.applicationContext

    override suspend fun token(): String? = messaging()?.token?.outcome()

    override suspend fun delete() {
        messaging()?.deleteToken()?.outcome()
    }

    private fun messaging(): FirebaseMessaging? =
        if (FirebaseApp.getApps(appContext).isEmpty()) null else FirebaseMessaging.getInstance()
}

/** The result of the task, or null when it failed: without Google Play services, a token request fails. */
private suspend fun <T> Task<T>.outcome(): T? = suspendCancellableCoroutine { continuation ->
    addOnCompleteListener { task -> continuation.resume(if (task.isSuccessful) task.result else null) }
}

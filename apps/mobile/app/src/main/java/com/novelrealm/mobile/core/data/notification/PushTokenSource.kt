package com.novelrealm.mobile.core.data.notification

/** The token Firebase Cloud Messaging reaches this install by. */
interface PushTokenSource {

    /** Null when push is unavailable: Firebase not configured in this build, or no Google Play services. */
    suspend fun token(): String?

    /** Deletes the token, so that a server that still holds it reaches nothing. */
    suspend fun delete()
}

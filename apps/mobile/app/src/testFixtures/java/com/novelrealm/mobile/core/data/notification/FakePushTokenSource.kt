package com.novelrealm.mobile.core.data.notification

/** A token source holding [token], null for a phone without push, which counts the deletions it is asked. */
class FakePushTokenSource(var token: String? = "token-1") : PushTokenSource {

    var deletions = 0
        private set

    override suspend fun token(): String? = token

    override suspend fun delete() {
        deletions += 1
    }
}

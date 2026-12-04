package com.novelrealm.mobile.core.data.release

import com.novelrealm.client.api.ReleaseApi
import com.novelrealm.client.model.LatestReleaseResponse

/** A [ReleaseApi] that answers through [onLatest], which a test replaces; by default the server runs no release. */
class FakeReleaseApi : ReleaseApi {

    var onLatest: suspend () -> LatestReleaseResponse = { release(version = null) }

    override suspend fun latest(): LatestReleaseResponse = onLatest()
}

/** The release a server advertises, with the URLs the API builds for it. */
fun release(version: String?, minimumVersion: String? = null) = LatestReleaseResponse(
    version = version,
    apkUrl = version?.let { "https://github.com/o/r/releases/download/v$it/novel-realm-$it.apk" },
    notesUrl = version?.let { "https://github.com/o/r/releases/tag/v$it" },
    minimumVersion = minimumVersion,
)

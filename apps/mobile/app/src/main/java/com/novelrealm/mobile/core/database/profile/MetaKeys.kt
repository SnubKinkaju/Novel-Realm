package com.novelrealm.mobile.core.database.profile

/** The keys of the `meta` table of a profile. */
object MetaKeys {
    const val PROFILE_KIND = "profile_kind"
    const val ACCOUNT_ID = "account_id"
    const val DEVICE_ID = "device_id"
    const val SYNC_CURSOR = "sync_cursor"
    const val LAST_BATCH_ID = "last_batch_id"
    const val SERVER_CLOCK_OFFSET_MS = "server_clock_offset_ms"
    const val LAST_HLC = "last_hlc"
    const val INFLIGHT_BATCH = "inflight_batch"

    /** `<batch id>:<chunks>`: the chunks of the in-flight batch's chapters already acknowledged. */
    const val ACKNOWLEDGED_CHUNKS = "acknowledged_chunks"
    const val LAST_SYNC_AT = "last_sync_at"
    const val LAST_SYNC_ERROR = "last_sync_error"
    const val CLEANUP_AT = "cleanup_at"
    const val INDEX_VERSION_AT_REJECTION = "index_version_at_rejection"

    const val KIND_LOCAL = "local"
    const val KIND_ACCOUNT = "account"
}

package com.novelrealm.mobile.core.data.updates

import com.novelrealm.client.api.UpdatesApi
import com.novelrealm.client.model.UpdateEntryResponse
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.safeApiCall

/** The recent updates of the library: the chapters of the last three months, newest first, as Mihon's Updates tab. */
class UpdatesRepository(private val updatesApi: UpdatesApi, private val snapshots: UpdatesSnapshotStore) {

    /** The updates as they last loaded on this device, or null before the first load of this account. */
    suspend fun cached(): List<UpdateEntryResponse>? = snapshots.read()

    suspend fun recentUpdates(): ApiResult<List<UpdateEntryResponse>> {
        val owner = snapshots.owner()
        val result = safeApiCall { updatesApi.list() }

        if (result is ApiResult.Success) snapshots.write(result.data, owner)

        return result
    }
}

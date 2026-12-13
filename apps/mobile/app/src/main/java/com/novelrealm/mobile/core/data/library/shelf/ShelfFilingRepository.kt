package com.novelrealm.mobile.core.data.library.shelf

import com.novelrealm.client.api.CategoryApi
import com.novelrealm.client.api.LibraryFilingApi
import com.novelrealm.client.api.ShelfOrderApi
import com.novelrealm.client.api.ShelfPreferenceApi
import com.novelrealm.client.model.CategoryNameRequest
import com.novelrealm.client.model.FilingRequest
import com.novelrealm.client.model.ShelfOrderRequest
import com.novelrealm.client.model.ShelfPreferenceResponse
import com.novelrealm.client.model.ShelfVersionRequest
import com.novelrealm.mobile.core.network.hasReason
import com.novelrealm.mobile.core.data.library.entry.LibraryMembership
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.network.safeApiCall
import java.util.concurrent.atomic.AtomicLong

internal val ApiResult.Error.missingShelfEntry: Boolean
    get() = hasReason("SHELF_OR_NOVEL_NOT_FOUND", java.net.HttpURLConnection.HTTP_NOT_FOUND)

class ShelfFilingRepository(
    private val filing: LibraryFilingApi,
    private val shelves: ShelfOrderApi,
    private val preferences: ShelfPreferenceApi,
    private val categories: CategoryApi,
    private val membership: LibraryMembership = LibraryMembership(account = { null }),
) {
    private val shelfChanges = AtomicLong()

    /** Grows with every shelf this app creates or orders and every destination it sets, for a kept choice to drop. */
    val shelfVersion: Long get() = shelfChanges.get()

    suspend fun summary() = safeApiCall { shelves.summary() }

    suspend fun entry(novelId: Long) = safeApiCall { filing.get(novelId) }

    suspend fun add(novelId: Long, request: FilingRequest = FilingRequest()) =
        safeApiCall { filing.add(novelId, request) }.also { if (it is ApiResult.Success) membership.added(novelId) }

    suspend fun replace(novelId: Long, request: FilingRequest) = safeApiCall { filing.replace(novelId, request) }

    suspend fun reorder(ids: List<Long>, version: String) =
        safeApiCall { shelves.reorder(ShelfOrderRequest(ids, version)) }.also(::countShelfChange)

    suspend fun create(name: String, version: String) =
        safeApiCall { shelves.byName(name, ShelfVersionRequest(version)) }.also(::countShelfChange)

    suspend fun rename(id: Long, name: String) = safeApiCall { categories.rename(id, CategoryNameRequest(name)) }

    suspend fun delete(id: Long, onlyIfEmpty: Boolean = false) = safeApiCall { categories.delete(id, onlyIfEmpty) }

    suspend fun preference() = safeApiCall { preferences.get() }

    suspend fun setPreference(value: ShelfPreferenceResponse) =
        safeApiCall { preferences.set(value) }.also(::countShelfChange)

    private fun countShelfChange(result: ApiResult<*>) {
        if (result is ApiResult.Success) shelfChanges.incrementAndGet()
    }
}

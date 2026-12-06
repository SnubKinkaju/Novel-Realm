package com.novelrealm.mobile.core.data.library.shelf

import com.novelrealm.client.model.ShelfDestinationType
import com.novelrealm.client.model.ShelfPreferenceResponse
import com.novelrealm.mobile.core.data.library.entry.flatMap
import com.novelrealm.mobile.core.network.ApiResult
import java.net.HttpURLConnection.HTTP_CONFLICT

internal suspend fun ShelfFilingRepository.recreateShelf(name: String): ApiResult<Long> = summary().flatMap { before ->
    if (before.categories.any { it.name.equals(name, ignoreCase = true) }) {
        ApiResult.Error(HTTP_CONFLICT, "Une étagère porte déjà ce nom.")
    } else create(name, before.shelfVersion).flatMap { ApiResult.Success(it.id) }
}

internal suspend fun ShelfFilingRepository.restoreDestination(id: Long): ApiResult<*> =
    preference().flatMap { current ->
        if (current.mode == ShelfDestinationType.UNCATEGORIZED) {
            setPreference(ShelfPreferenceResponse(id, ShelfDestinationType.CATEGORY))
        } else ApiResult.Success(current)
    }

internal suspend fun ShelfFilingRepository.restoreOrder(id: Long, nextId: Long): ApiResult<*> =
    summary().flatMap { current ->
        val ids = current.categories.map { it.id }.toMutableList()

        if (!ids.remove(id)) return@flatMap ApiResult.Error(HTTP_CONFLICT, "Cette étagère a été supprimée.")

        val index = ids.indexOf(nextId)

        if (index < 0) ApiResult.Success(current) else {
            ids.add(index, id)
            reorder(ids, current.shelfVersion)
        }
    }

package com.novelrealm.mobile.core.data.library.shelf

import com.novelrealm.client.model.ShelfDestinationType
import com.novelrealm.client.model.ShelfPreferenceResponse
import com.novelrealm.mobile.core.data.library.entry.flatMap
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.ui.shelfchoice.ShelfRestoration

internal fun <T> ApiResult<T>.restoration(): ShelfRestoration<T> = when (this) {
    is ApiResult.Success -> ShelfRestoration.Restored(data)
    is ApiResult.Error -> ShelfRestoration.Failure(this)
}

internal suspend fun ShelfFilingRepository.recreateShelf(name: String): ShelfRestoration<Long> {
    val before = when (val result = summary()) {
        is ApiResult.Error -> return ShelfRestoration.Failure(result)
        is ApiResult.Success -> result.data
    }

    return if (before.categories.any { it.name.equals(name, ignoreCase = true) }) {
        ShelfRestoration.Conflict.NameTaken
    } else {
        create(name, before.shelfVersion).flatMap { ApiResult.Success(it.id) }.restoration()
    }
}

internal suspend fun ShelfFilingRepository.restoreDestination(id: Long): ApiResult<*> =
    preference().flatMap { current ->
        if (current.mode == ShelfDestinationType.UNCATEGORIZED) {
            setPreference(ShelfPreferenceResponse(id, ShelfDestinationType.CATEGORY))
        } else ApiResult.Success(current)
    }

internal suspend fun ShelfFilingRepository.restoreOrder(id: Long, nextId: Long): ShelfRestoration<*> {
    val current = when (val result = summary()) {
        is ApiResult.Error -> return ShelfRestoration.Failure(result)
        is ApiResult.Success -> result.data
    }

    val ids = current.categories.map { it.id }.toMutableList()

    val removed = ids.remove(id)
    val index = ids.indexOf(nextId)

    return when {
        !removed -> ShelfRestoration.Conflict.ShelfDeleted
        index < 0 -> ShelfRestoration.Restored(current)
        else -> {
            ids.add(index, id)
            reorder(ids, current.shelfVersion).restoration()
        }
    }
}

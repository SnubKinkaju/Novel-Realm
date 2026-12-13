package com.novelrealm.mobile.core.ui.shelfchoice

import com.novelrealm.mobile.core.network.ApiResult

internal sealed interface ShelfRestoration<out T> {
    data class Restored<T>(val value: T) : ShelfRestoration<T>
    data class Failure(val error: ApiResult.Error) : ShelfRestoration<Nothing>
    enum class Conflict : ShelfRestoration<Nothing> { NameTaken, ShelfDeleted, PlacementChanged }
}

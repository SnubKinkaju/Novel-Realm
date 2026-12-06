package com.novelrealm.mobile.feature.profile.showcase

import com.novelrealm.client.model.ShowcaseNovelResponse
import com.novelrealm.mobile.core.network.ApiResult

internal const val MAX_SHOWCASE = 3

data class ShowcaseUiState(
    val books: List<ShowcaseNovelResponse>? = null,
    val original: List<Long> = emptyList(),
    val selected: List<Long> = emptyList(),
    val error: ApiResult.Error? = null,
    val saving: Boolean = false,
    val saved: Boolean = false,
) {
    internal val hasChanges get() = books != null && selected != original

    /** Every place is taken: another novel only comes in by replacing one. */
    internal val full get() = selected.size >= MAX_SHOWCASE

    /** The chosen novels in their order, the order of the profile's shelf. */
    internal val chosen: List<ShowcaseNovelResponse>
        get() = selected.mapNotNull { id -> books.orEmpty().firstOrNull { it.id == id } }
}

sealed interface ShowcaseAction {
    data object Load : ShowcaseAction
    data class Toggle(val id: Long) : ShowcaseAction

    /** [incoming] takes the place of [outgoing], at the same rank. */
    data class Replace(val outgoing: Long, val incoming: Long) : ShowcaseAction
    data object Save : ShowcaseAction
}

/** The selection once [outgoing] gave its place to [incoming]; unchanged when either is not where it should be. */
internal fun List<Long>.replacing(outgoing: Long, incoming: Long): List<Long> =
    if (outgoing !in this || incoming in this) this else map { if (it == outgoing) incoming else it }

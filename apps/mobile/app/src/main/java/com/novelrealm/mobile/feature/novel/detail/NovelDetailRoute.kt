package com.novelrealm.mobile.feature.novel.detail

import com.novelrealm.client.model.MessageShareResponse
import kotlinx.serialization.Serializable

@Serializable
data class NovelDetailRoute(val novelId: Long)

data class NovelDetailNavigation(
    val onBack: () -> Unit,
    val onOpenReader: (novelId: Long, chapterId: Long, fromTop: Boolean) -> Unit,
    val onOpenReviews: (novelId: Long, caughtUp: Boolean) -> Unit,
    val onSearch: (term: String, genreId: Long?) -> Unit,
    /** « Envoyer en message »: the root opens its sheet over the page. */
    val onSendTo: (MessageShareResponse) -> Unit = {},
)

package com.novelrealm.mobile.feature.novel.detail

import androidx.navigation3.runtime.NavKey
import com.novelrealm.client.model.MessageShareResponse
import com.novelrealm.mobile.core.ui.opening.Opening
import com.novelrealm.mobile.core.ui.opening.TracedRoute
import kotlinx.serialization.Serializable

@Serializable
data class NovelDetailRoute(val novelId: Long) : NavKey, TracedRoute {
    override val opening: Opening get() = Opening.Novel
}

data class NovelDetailNavigation(
    val onBack: () -> Unit,
    val onOpenReader: (novelId: Long, chapterId: Long, fromTop: Boolean) -> Unit,
    val onOpenReviews: (novelId: Long, caughtUp: Boolean) -> Unit,
    val onSearch: (term: String, genreId: Long?) -> Unit,
    /** « Envoyer en message »: the root opens its sheet over the page. */
    val onSendTo: (MessageShareResponse) -> Unit = {},
)

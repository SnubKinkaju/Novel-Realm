package com.novelrealm.mobile.feature.explore.lookup

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@SerialName("com.novelrealm.mobile.feature.novel.detail.NovelLookupRoute")
data class NovelLookupRoute(val term: String, val genreId: Long? = null) : NavKey

data class NovelLookupNavigation(val onBack: () -> Unit, val onOpen: (Long) -> Unit)

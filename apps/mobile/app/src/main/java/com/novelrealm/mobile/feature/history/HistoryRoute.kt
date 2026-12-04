package com.novelrealm.mobile.feature.history

import kotlinx.serialization.Serializable

@Serializable
data object HistoryRoute

data class HistoryNavigation(val onOpenReader: (novelId: Long, chapterId: Long) -> Unit)
